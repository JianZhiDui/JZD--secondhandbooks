package com.campus.books.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/** 浏览历史：同一用户同一本书只保留一条，再次浏览只刷新 viewedAt。 */
@Entity
@Table(name = "browse_history", uniqueConstraints =
        @UniqueConstraint(name = "uk_history_user_book", columnNames = {"user_id", "book_id"}))
public class BrowseHistory {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false) private User user;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "book_id", nullable = false) private Book book;
    @Column(name = "viewed_at", nullable = false)
    private LocalDateTime viewedAt = LocalDateTime.now();

    public Long getId() { return id; }
    public User getUser() { return user; }
    public void setUser(User v) { this.user = v; }
    public Book getBook() { return book; }
    public void setBook(Book v) { this.book = v; }
    public LocalDateTime getViewedAt() { return viewedAt; }
    public void setViewedAt(LocalDateTime v) { this.viewedAt = v; }
}
