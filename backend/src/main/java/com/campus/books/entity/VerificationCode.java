package com.campus.books.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/** 邮箱验证码：只存 SHA-256 哈希，有过期和已用标记。 */
@Entity
@Table(name = "verification_code")
public class VerificationCode {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false, length = 128) private String email;
    @Column(name = "code_hash", nullable = false, length = 64) private String codeHash;
    @Column(nullable = false, length = 20) private String purpose = "REGISTER";
    @Column(name = "expires_at", nullable = false) private LocalDateTime expiresAt;
    @Column(nullable = false) private Boolean used = false;
    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    public Long getId() { return id; }
    public String getEmail() { return email; }
    public void setEmail(String v) { this.email = v; }
    public String getCodeHash() { return codeHash; }
    public void setCodeHash(String v) { this.codeHash = v; }
    public String getPurpose() { return purpose; }
    public void setPurpose(String v) { this.purpose = v; }
    public LocalDateTime getExpiresAt() { return expiresAt; }
    public void setExpiresAt(LocalDateTime v) { this.expiresAt = v; }
    public Boolean getUsed() { return used; }
    public void setUsed(Boolean v) { this.used = v; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
