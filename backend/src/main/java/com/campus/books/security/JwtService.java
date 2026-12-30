package com.campus.books.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

/** JWT 签发与校验：subject=用户ID，默认 72 小时过期。 */
@Service
public class JwtService {
    private final SecretKey key;
    private final long expireMillis;

    public JwtService(@Value("${app.jwt.secret:}") String secret,
                      @Value("${app.jwt.expire-hours:72}") long expireHours) {
        // JWT_SECRET 未注入或太短时用内置演示默认值，保证 Altare 只注入 MYSQL_* 也能启动；
        // 正式部署仍应注入随机长 JWT_SECRET，改后旧令牌失效需重新登录。
        String effective = (secret == null || secret.trim().length() < 32)
                ? "dev-only-secret-please-change-in-production-2026" : secret.trim();
        this.key = Keys.hmacShaKeyFor(effective.getBytes(StandardCharsets.UTF_8));
        this.expireMillis = expireHours * 3600_000L;
    }

    public String issue(Long userId, String email) {
        Date now = new Date();
        return Jwts.builder()
                .subject(String.valueOf(userId))
                .claim("email", email)
                .issuedAt(now)
                .expiration(new Date(now.getTime() + expireMillis))
                .signWith(key)
                .compact();
    }

    /** 校验通过返回用户ID，失败抛异常由拦截器转 401。 */
    public Long parseUserId(String token) {
        Claims claims = Jwts.parser().verifyWith(key).build()
                .parseSignedClaims(token).getPayload();
        return Long.valueOf(claims.getSubject());
    }
}
