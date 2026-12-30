package com.campus.books.service;

import com.campus.books.dto.Dtos.*;
import com.campus.books.entity.User;
import com.campus.books.entity.VerificationCode;
import com.campus.books.repository.UserRepository;
import com.campus.books.repository.VerificationCodeRepository;
import com.campus.books.security.JwtService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.HexFormat;

/**
 * QQ 邮箱 + 密码 + 邮箱验证码注册，BCrypt 存密码，JWT 登录令牌。
 * 验证码：6 位数字，存 SHA-256 哈希，5 分钟过期，60 秒内不可重发，用后失效。
 */
@Service
public class AuthService {
    private final UserRepository users;
    private final VerificationCodeRepository codes;
    private final MailService mail;
    private final JwtService jwt;
    private final MajorService majors;
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
    private final SecureRandom random = new SecureRandom();
    private final int expireMinutes;
    private final int resendSeconds;

    public AuthService(UserRepository users, VerificationCodeRepository codes,
                       MailService mail, JwtService jwt, MajorService majors,
                       @Value("${app.verification-code.expire-minutes:5}") int expireMinutes,
                       @Value("${app.verification-code.resend-seconds:60}") int resendSeconds) {
        this.users = users; this.codes = codes; this.mail = mail; this.jwt = jwt;
        this.majors = majors;
        this.expireMinutes = expireMinutes; this.resendSeconds = resendSeconds;
    }

    @Transactional
    public SendCodeView sendRegisterCode(String email) {
        String normalized = email.trim().toLowerCase();
        if (users.existsByEmail(normalized)) {
            throw new IllegalArgumentException("该邮箱已注册，请直接登录");
        }
        codes.findFirstByEmailAndPurposeOrderByIdDesc(normalized, "REGISTER").ifPresent(last -> {
            if (last.getCreatedAt().plusSeconds(resendSeconds).isAfter(LocalDateTime.now())) {
                throw new IllegalArgumentException("验证码发送太频繁，请 " + resendSeconds + " 秒后再试");
            }
        });
        String code = String.format("%06d", random.nextInt(1_000_000));
        VerificationCode vc = new VerificationCode();
        vc.setEmail(normalized);
        vc.setCodeHash(sha256(code));
        vc.setPurpose("REGISTER");
        vc.setExpiresAt(LocalDateTime.now().plusMinutes(expireMinutes));
        codes.save(vc);
        try {
            mail.sendVerificationCode(normalized, code, expireMinutes);
        } catch (RuntimeException e) {
            codes.delete(vc); // 发信失败不占用 60 秒限频，用户改好配置可立即重发
            throw e;
        }
        // 演示模式才回传 demoCode，正式模式为 null
        return new SendCodeView("验证码已发送到 " + normalized,
                mail.isDemoMode() ? code : null, expireMinutes);
    }

    @Transactional
    public AuthView register(RegisterRequest req) {
        String email = req.email().trim().toLowerCase();
        if (users.existsByEmail(email)) {
            throw new IllegalArgumentException("该邮箱已注册，请直接登录");
        }
        String major = majors.validateMajor(req.major());
        VerificationCode vc = codes.findFirstByEmailAndPurposeOrderByIdDesc(email, "REGISTER")
                .orElseThrow(() -> new IllegalArgumentException("请先获取邮箱验证码"));
        if (Boolean.TRUE.equals(vc.getUsed())) {
            throw new IllegalArgumentException("验证码已使用，请重新获取");
        }
        if (vc.getExpiresAt().isBefore(LocalDateTime.now())) {
            throw new IllegalArgumentException("验证码已过期，请重新获取");
        }
        if (!vc.getCodeHash().equals(sha256(req.code().trim()))) {
            throw new IllegalArgumentException("验证码不正确");
        }
        vc.setUsed(true);
        codes.save(vc);

        User u = new User();
        u.setEmail(email);
        u.setPasswordHash(encoder.encode(req.password()));
        u.setNickname(req.nickname().trim());
        u.setMajor(major);
        u.setGrade(req.grade());
        u.setDorm(req.dorm());
        u.setCredit(100);
        u.setRole("USER");
        u.setStatus("ACTIVE");
        users.save(u);
        return new AuthView(jwt.issue(u.getId(), u.getEmail()), UserView.of(u));
    }

    public AuthView login(LoginRequest req) {
        User u = users.findByEmail(req.email().trim().toLowerCase())
                .orElseThrow(() -> new IllegalArgumentException("邮箱或密码错误"));
        if (!encoder.matches(req.password(), u.getPasswordHash())) {
            throw new IllegalArgumentException("邮箱或密码错误");
        }
        if ("DISABLED".equals(u.getStatus())) {
            throw new IllegalArgumentException("账号已被管理员禁用，请联系管理员");
        }
        if (!u.isActive()) {
            throw new IllegalArgumentException("账号不存在或已删除");
        }
        return new AuthView(jwt.issue(u.getId(), u.getEmail()), UserView.of(u));
    }

    /** 取当前用户并校验账号状态：被禁用/删除后旧 token 立即失效。 */
    public User requireUser(Long id) {
        User u = users.findById(id)
                .orElseThrow(() -> new IllegalStateException("登录已过期，请重新登录"));
        if ("DISABLED".equals(u.getStatus())) {
            throw new IllegalStateException("账号已被管理员禁用，请联系管理员");
        }
        if (!u.isActive()) {
            throw new IllegalStateException("账号不存在或已删除，请重新登录");
        }
        return u;
    }

    /** 修改密码（管理员首次登录后务必改初始密码，普通用户同样可用）。 */
    @Transactional
    public void changePassword(Long userId, ChangePasswordRequest req) {
        User u = requireUser(userId);
        if (!encoder.matches(req.oldPassword(), u.getPasswordHash())) {
            throw new IllegalArgumentException("原密码不正确");
        }
        u.setPasswordHash(encoder.encode(req.newPassword()));
        users.save(u);
    }

    @Transactional
    public UserView updateProfile(Long userId, ProfileRequest req) {
        User u = requireUser(userId);
        // 先全部校验再改字段，校验失败不落半成品
        String major = req.major() == null ? null : majors.validateMajor(req.major());
        String avatarUrl = validateAvatarUrl(req.avatarUrl());
        if (req.nickname() != null && !req.nickname().isBlank()) u.setNickname(req.nickname().trim());
        if (req.major() != null) u.setMajor(major);
        if (req.grade() != null) u.setGrade(req.grade());
        if (req.dorm() != null) u.setDorm(req.dorm());
        if (req.avatarUrl() != null) u.setAvatarUrl(avatarUrl);
        return UserView.of(users.save(u));
    }

    /** 头像地址：空字符串表示清除（返回 null）；非空必须是 http/https 公网地址。 */
    static String validateAvatarUrl(String avatarUrl) {
        if (avatarUrl == null) return null;
        String url = avatarUrl.trim();
        if (url.isEmpty()) return null;
        if (url.length() > 1000
                || !(url.startsWith("https://") || url.startsWith("http://"))) {
            throw new IllegalArgumentException("头像地址不正确，请重新上传头像");
        }
        return url;
    }

    static String sha256(String s) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(s.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
