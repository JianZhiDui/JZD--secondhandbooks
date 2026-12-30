package com.campus.books.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/**
 * 举报：targetType=BOOK 举报发布 / USER 举报用户，targetId 为对应 id（多态，不建外键）。
 * status：PENDING 待处理 / RESOLVED 已处理 / DISMISSED 已驳回。
 */
@Entity
@Table(name = "report")
public class Report {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "reporter_id", nullable = false) private User reporter;
    @Column(name = "target_type", nullable = false, length = 10) private String targetType;
    @Column(name = "target_id", nullable = false) private Long targetId;
    @Column(nullable = false, length = 100) private String reason;
    @Column(length = 1000) private String detail;
    @Column(nullable = false, length = 20) private String status = "PENDING";
    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();
    @Column(name = "handled_by") private Long handledBy;
    @Column(name = "handled_at") private LocalDateTime handledAt;

    public Long getId() { return id; }
    public User getReporter() { return reporter; }
    public void setReporter(User v) { this.reporter = v; }
    public String getTargetType() { return targetType; }
    public void setTargetType(String v) { this.targetType = v; }
    public Long getTargetId() { return targetId; }
    public void setTargetId(Long v) { this.targetId = v; }
    public String getReason() { return reason; }
    public void setReason(String v) { this.reason = v; }
    public String getDetail() { return detail; }
    public void setDetail(String v) { this.detail = v; }
    public String getStatus() { return status; }
    public void setStatus(String v) { this.status = v; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public Long getHandledBy() { return handledBy; }
    public void setHandledBy(Long v) { this.handledBy = v; }
    public LocalDateTime getHandledAt() { return handledAt; }
    public void setHandledAt(LocalDateTime v) { this.handledAt = v; }
}
