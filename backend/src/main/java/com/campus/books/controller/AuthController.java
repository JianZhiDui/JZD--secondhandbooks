package com.campus.books.controller;

import com.campus.books.dto.Dtos.*;
import com.campus.books.security.AuthInterceptor;
import com.campus.books.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

/** QQ 邮箱验证码注册 + 密码登录 + JWT。 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final AuthService auth;

    public AuthController(AuthService auth) { this.auth = auth; }

    /** 发送注册验证码（演示模式响应带 demoCode，正式模式真发 QQ 邮件） */
    @PostMapping("/send-code")
    public SendCodeView sendCode(@Valid @RequestBody SendCodeRequest req) {
        return auth.sendRegisterCode(req.email());
    }

    @PostMapping("/register")
    public AuthView register(@Valid @RequestBody RegisterRequest req) {
        return auth.register(req);
    }

    @PostMapping("/login")
    public AuthView login(@Valid @RequestBody LoginRequest req) {
        return auth.login(req);
    }

    /** 当前登录用户（需 JWT） */
    @GetMapping("/me")
    public UserView me(HttpServletRequest req) {
        return UserView.of(auth.requireUser(AuthInterceptor.currentUserId(req)));
    }

    /** 修改密码（需 JWT；管理员首次登录后请立即改初始密码） */
    @PutMapping("/password")
    public java.util.Map<String, String> changePassword(HttpServletRequest req,
                                  @Valid @RequestBody ChangePasswordRequest body) {
        auth.changePassword(AuthInterceptor.currentUserId(req), body);
        return java.util.Map.of("message", "密码已修改");
    }

    @PutMapping("/profile")
    public UserView updateProfile(HttpServletRequest req,
                                  @Valid @RequestBody ProfileRequest body) {
        return auth.updateProfile(AuthInterceptor.currentUserId(req), body);
    }
}
