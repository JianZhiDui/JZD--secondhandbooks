package com.campus.books.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "trade_order")
public class Order {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "book_id", nullable = false) private Book book;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "buyer_id", nullable = false) private User buyer;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "seller_id", nullable = false) private User seller;
    /** NEGOTIATING 待协商 / MEETING 待面交 / DONE 已完成 / CANCELLED 已取消 */
    @Column(nullable = false, length = 20) private String status = "NEGOTIATING";
    @Column(name = "trade_place", length = 100) private String tradePlace;
    @Column(name = "trade_time", length = 50) private String tradeTime;
    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    public Long getId() { return id; }
    public Book getBook() { return book; }
    public void setBook(Book v) { this.book = v; }
    public User getBuyer() { return buyer; }
    public void setBuyer(User v) { this.buyer = v; }
    public User getSeller() { return seller; }
    public void setSeller(User v) { this.seller = v; }
    public String getStatus() { return status; }
    public void setStatus(String v) { this.status = v; }
    public String getTradePlace() { return tradePlace; }
    public void setTradePlace(String v) { this.tradePlace = v; }
    public String getTradeTime() { return tradeTime; }
    public void setTradeTime(String v) { this.tradeTime = v; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
