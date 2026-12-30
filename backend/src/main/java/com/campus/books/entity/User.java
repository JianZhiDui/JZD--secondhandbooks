package com.campus.books.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/** 用户：QQ 邮箱登录，密码只存 BCrypt 哈希。 */
@Entity
@Table(name = "app_user")
public class User {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(unique = true, nullable = false, length = 128)
    private String email;
    @Column(name = "password_hash", nullable = false, length = 100)
    private String passwordHash;
    @Column(nullable = false, length = 50)
    private String nickname;
    @Column(length = 50) private String major;
    private Integer grade;
    @Column(length = 50) private String dorm;
    /** 头像图片 URL（阿里云 OSS 公网地址，可空，前端显示默认头像） */
    @Column(name = "avatar_url", length = 1000) private String avatarUrl;
    @Column(nullable = false)
    private Integer credit = 100;
    /** 角色：USER 普通用户 / ADMIN 管理员 */
    @Column(nullable = false, length = 20)
    private String role = "USER";
    /** 账号状态：ACTIVE 正常 / DISABLED 已禁用 / DELETED 已删除（软删除，保留订单审计） */
    @Column(nullable = false, length = 20)
    private String status = "ACTIVE";
    @Column(name = "deleted_at")
    private LocalDateTime deletedAt;
    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    public Long getId() { return id; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getPasswordHash() { return passwordHash; }
    public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }
    public String getNickname() { return nickname; }
    public void setNickname(String nickname) { this.nickname = nickname; }
    public String getMajor() { return major; }
    public void setMajor(String major) { this.major = major; }
    public Integer getGrade() { return grade; }
    public void setGrade(Integer grade) { this.grade = grade; }
    public String getDorm() { return dorm; }
    public void setDorm(String dorm) { this.dorm = dorm; }
    public String getAvatarUrl() { return avatarUrl; }
    public void setAvatarUrl(String avatarUrl) { this.avatarUrl = avatarUrl; }
    public Integer getCredit() { return credit; }
    public void setCredit(Integer credit) { this.credit = credit; }
    public String getRole() { return role; }
    public void setRole(String role) { this.role = role; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public LocalDateTime getDeletedAt() { return deletedAt; }
    public void setDeletedAt(LocalDateTime deletedAt) { this.deletedAt = deletedAt; }
    @Transient
    public boolean isAdmin() { return "ADMIN".equals(role); }
    @Transient
    public boolean isActive() { return "ACTIVE".equals(status); }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
