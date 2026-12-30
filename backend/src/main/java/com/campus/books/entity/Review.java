package com.campus.books.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/** 评价：一笔完成订单双方各评一次，评分影响信用分。 */
@Entity
@Table(name = "review", uniqueConstraints =
        @UniqueConstraint(name = "uk_review_order_reviewer", columnNames = {"order_id", "reviewer_id"}))
public class Review {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id", nullable = false) private Order order;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "reviewer_id", nullable = false) private User reviewer;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "reviewee_id", nullable = false) private User reviewee;
    @Column(nullable = false) private Integer rating;
    @Column(length = 500) private String content;
    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    public Long getId() { return id; }
    public Order getOrder() { return order; }
    public void setOrder(Order v) { this.order = v; }
    public User getReviewer() { return reviewer; }
    public void setReviewer(User v) { this.reviewer = v; }
    public User getReviewee() { return reviewee; }
    public void setReviewee(User v) { this.reviewee = v; }
    public Integer getRating() { return rating; }
    public void setRating(Integer v) { this.rating = v; }
    public String getContent() { return content; }
    public void setContent(String v) { this.content = v; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
