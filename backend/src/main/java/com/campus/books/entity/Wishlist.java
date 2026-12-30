package com.campus.books.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/**
 * 愿望单（求购）：isbn/title/keyword 至少填一项。
 * 有新书发布且匹配时，站内消息提醒愿望单用户（卖家本人除外）。
 */
@Entity
@Table(name = "wishlist")
public class Wishlist {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false) private User user;
    @Column(length = 32) private String isbn;
    @Column(length = 200) private String title;
    @Column(name = "`keyword`", length = 100) private String keyword;
    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    public Long getId() { return id; }
    public User getUser() { return user; }
    public void setUser(User v) { this.user = v; }
    public String getIsbn() { return isbn; }
    public void setIsbn(String v) { this.isbn = v; }
    public String getTitle() { return title; }
    public void setTitle(String v) { this.title = v; }
    public String getKeyword() { return keyword; }
    public void setKeyword(String v) { this.keyword = v; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
