package com.campus.books.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/** 管理员操作审计：谁在什么时候对什么做了什么，删书/删用户都留痕。 */
@Entity
@Table(name = "admin_audit_log")
public class AdminAuditLog {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "admin_id", nullable = false) private Long adminId;
    @Column(name = "admin_email", nullable = false, length = 128) private String adminEmail;
    /** DELETE_BOOK / OFFLINE_BOOK / DISABLE_USER / ENABLE_USER / DELETE_USER */
    @Column(nullable = false, length = 30) private String action;
    @Column(name = "target_type", nullable = false, length = 20) private String targetType;
    @Column(name = "target_id", nullable = false) private Long targetId;
    @Column(length = 500) private String detail;
    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    public Long getId() { return id; }
    public Long getAdminId() { return adminId; }
    public void setAdminId(Long v) { this.adminId = v; }
    public String getAdminEmail() { return adminEmail; }
    public void setAdminEmail(String v) { this.adminEmail = v; }
    public String getAction() { return action; }
    public void setAction(String v) { this.action = v; }
    public String getTargetType() { return targetType; }
    public void setTargetType(String v) { this.targetType = v; }
    public Long getTargetId() { return targetId; }
    public void setTargetId(Long v) { this.targetId = v; }
    public String getDetail() { return detail; }
    public void setDetail(String v) { this.detail = v; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
