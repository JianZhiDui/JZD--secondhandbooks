package com.campus.books.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "book")
public class Book {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false, length = 200) private String title;
    @Column(length = 100) private String author;
    @Column(length = 20) private String isbn;
    @Column(length = 30) private String category;
    @Column(nullable = false, precision = 10, scale = 2) private BigDecimal price;
    @Column(name = "orig_price", precision = 10, scale = 2) private BigDecimal origPrice;
    @Column(name = "`condition`", length = 20) private String condition;
    @Column(length = 100) private String course;
    @Column(length = 50) private String major;
    private Integer semester;
    @Column(name = "trade_place", length = 100) private String tradePlace;
    @Column(length = 500) private String description;
    /** 版次，如「第七版」（v7 发布必填） */
    @Column(length = 50) private String edition;
    /** 瑕疵说明，如「无笔记/有划线/封面折痕」（v7 发布必填） */
    @Column(length = 500) private String defect;
    /** 书籍实拍图（阿里云 OSS 公网 URL，最多 2 张；为空前端显示默认色块封面） */
    @Column(name = "image_url1", length = 1000) private String imageUrl1;
    @Column(name = "image_url2", length = 1000) private String imageUrl2;
    /** ON_SALE 在售 / RESERVED 已下单锁定 / SOLD 已售 / OFFLINE 下架 / DELETED 管理员删除（软删除，保留订单审计） */
    @Column(nullable = false, length = 20) private String status = "ON_SALE";
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "seller_id", nullable = false)
    private User seller;
    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    public Long getId() { return id; }
    public String getTitle() { return title; }
    public void setTitle(String v) { this.title = v; }
    public String getAuthor() { return author; }
    public void setAuthor(String v) { this.author = v; }
    public String getIsbn() { return isbn; }
    public void setIsbn(String v) { this.isbn = v; }
    public String getCategory() { return category; }
    public void setCategory(String v) { this.category = v; }
    public BigDecimal getPrice() { return price; }
    public void setPrice(BigDecimal v) { this.price = v; }
    public BigDecimal getOrigPrice() { return origPrice; }
    public void setOrigPrice(BigDecimal v) { this.origPrice = v; }
    public String getCondition() { return condition; }
    public void setCondition(String v) { this.condition = v; }
    public String getCourse() { return course; }
    public void setCourse(String v) { this.course = v; }
    public String getMajor() { return major; }
    public void setMajor(String v) { this.major = v; }
    public Integer getSemester() { return semester; }
    public void setSemester(Integer v) { this.semester = v; }
    public String getTradePlace() { return tradePlace; }
    public void setTradePlace(String v) { this.tradePlace = v; }
    public String getDescription() { return description; }
    public void setDescription(String v) { this.description = v; }
    public String getEdition() { return edition; }
    public void setEdition(String v) { this.edition = v; }
    public String getDefect() { return defect; }
    public void setDefect(String v) { this.defect = v; }
    public String getImageUrl1() { return imageUrl1; }
    public void setImageUrl1(String v) { this.imageUrl1 = v; }
    public String getImageUrl2() { return imageUrl2; }
    public void setImageUrl2(String v) { this.imageUrl2 = v; }
    /** 非空图片 URL 列表（0-2 张），DTO 直接用。 */
    @Transient
    public java.util.List<String> getImageUrls() {
        java.util.List<String> urls = new java.util.ArrayList<>();
        if (imageUrl1 != null && !imageUrl1.isBlank()) urls.add(imageUrl1);
        if (imageUrl2 != null && !imageUrl2.isBlank()) urls.add(imageUrl2);
        return urls;
    }
    public String getStatus() { return status; }
    public void setStatus(String v) { this.status = v; }
    public User getSeller() { return seller; }
    public void setSeller(User v) { this.seller = v; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
