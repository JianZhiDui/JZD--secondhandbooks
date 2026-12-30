package com.campus.books.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/** 收藏：同一用户对同一本书只能收藏一次。 */
@Entity
@Table(name = "favorite", uniqueConstraints =
        @UniqueConstraint(name = "uk_favorite_user_book", columnNames = {"user_id", "book_id"}))
public class Favorite {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false) private User user;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "book_id", nullable = false) private Book book;
    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    public Long getId() { return id; }
    public User getUser() { return user; }
    public void setUser(User v) { this.user = v; }
    public Book getBook() { return book; }
    public void setBook(Book v) { this.book = v; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
