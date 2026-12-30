package com.campus.books.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/** 站内聊天消息，可关联一本书。 */
@Entity
@Table(name = "message")
public class Message {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "sender_id", nullable = false) private User sender;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "receiver_id", nullable = false) private User receiver;
    @Column(name = "book_id") private Long bookId;
    @Column(nullable = false, length = 1000) private String content;
    @Column(name = "is_read", nullable = false) private Boolean read = false;
    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    public Long getId() { return id; }
    public User getSender() { return sender; }
    public void setSender(User v) { this.sender = v; }
    public User getReceiver() { return receiver; }
    public void setReceiver(User v) { this.receiver = v; }
    public Long getBookId() { return bookId; }
    public void setBookId(Long v) { this.bookId = v; }
    public String getContent() { return content; }
    public void setContent(String v) { this.content = v; }
    public Boolean getRead() { return read; }
    public void setRead(Boolean v) { this.read = v; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
