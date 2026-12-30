package com.campus.books.dto;

import com.campus.books.entity.*;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.util.List;
import java.time.LocalDateTime;

/** 全部请求/响应 DTO 集中一处，实体不直接出接口（防密码哈希泄露、防懒加载循环）。 */
public final class Dtos {
    private Dtos() {}

    // ---------- 请求 ----------
    public record SendCodeRequest(
            @NotBlank @Email @Pattern(regexp = "^[A-Za-z0-9._%+-]+@qq\\.com$",
                    message = "请使用 QQ 邮箱注册") String email) {}

    public record RegisterRequest(
            @NotBlank @Email @Pattern(regexp = "^[A-Za-z0-9._%+-]+@qq\\.com$",
                    message = "请使用 QQ 邮箱注册") String email,
            @NotBlank @Size(min = 6, max = 32, message = "密码 6-32 位") String password,
            @NotBlank @Pattern(regexp = "^\\d{6}$", message = "验证码为 6 位数字") String code,
            @NotBlank @Size(max = 50) String nickname,
            String major, Integer grade, String dorm) {}

    public record LoginRequest(
            @NotBlank @Email String email,
            @NotBlank String password) {}

    /** 资料更新：字段为 null 表示不改；avatarUrl 传空字符串表示清除头像。 */
    public record ProfileRequest(
            @Size(max = 50) String nickname, String major, Integer grade, String dorm,
            @Size(max = 1000, message = "头像地址太长") String avatarUrl) {}

    public record ChangePasswordRequest(
            @NotBlank String oldPassword,
            @NotBlank @Size(min = 6, max = 32, message = "新密码 6-32 位") String newPassword) {}

    /**
     * 发布/编辑书籍（v7 校验收紧，服务层还会再校验一遍并给中文提示）：
     * 作者/原价/版次/成色/瑕疵必填，图片 1-2 张，
     * 售价 >0、不得高于原价、不得超过 1000 元。
     */
    public record BookRequest(
            @NotBlank(message = "书名不能为空") @Size(max = 200) String title,
            @NotBlank(message = "作者不能为空") @Size(max = 100) String author,
            String isbn, String category,
            @NotNull(message = "售价不能为空")
            @DecimalMin(value = "0.01", message = "售价必须大于 0") BigDecimal price,
            @NotNull(message = "原价不能为空")
            @DecimalMin(value = "0.01", message = "原价必须大于 0") BigDecimal origPrice,
            @NotBlank(message = "成色不能为空") @Size(max = 20) String condition,
            String course, String major, Integer semester,
            String tradePlace, @Size(max = 500) String description,
            @NotBlank(message = "版次不能为空，如「第七版」") @Size(max = 50) String edition,
            @NotBlank(message = "瑕疵说明不能为空，没有瑕疵请写「无明显瑕疵」")
            @Size(max = 500) String defect,
            @Size(min = 1, max = 2, message = "请上传 1-2 张书籍实拍图")
            List<String> imageUrls) {}

    public record OrderRequest(
            @NotNull Long bookId,
            @Size(max = 100) String tradePlace,
            @Size(max = 50) String tradeTime) {}

    /** 协商一致后填写/修改面交地点时间，双方任一方可填，填齐订单进入待面交。 */
    public record MeetingRequest(
            @NotBlank(message = "面交地点不能为空") @Size(max = 100) String tradePlace,
            @NotBlank(message = "面交时间不能为空") @Size(max = 50) String tradeTime) {}

    public record MessageRequest(
            @NotNull Long receiverId, Long bookId,
            @NotBlank @Size(max = 1000) String content) {}

    public record ReviewRequest(
            @NotNull Long orderId,
            @NotNull @Min(1) @Max(5) Integer rating,
            @Size(max = 500) String content) {}

    /** 愿望单：isbn/title/keyword 至少填一项（服务层校验）。 */
    public record WishlistRequest(
            @Size(max = 32, message = "ISBN 太长") String isbn,
            @Size(max = 200, message = "书名太长") String title,
            @Size(max = 100, message = "关键词太长") String keyword) {}

    /** 举报：targetType 为 BOOK 或 USER。 */
    public record ReportRequest(
            @NotBlank(message = "举报类型不能为空") String targetType,
            @NotNull(message = "举报对象不能为空") Long targetId,
            @NotBlank(message = "举报原因不能为空") @Size(max = 100) String reason,
            @Size(max = 1000, message = "补充说明太长") String detail) {}

    // ---------- 响应 ----------
    public record UserView(Long id, String email, String nickname, String major,
                           Integer grade, String dorm, Integer credit,
                           String role, String status, String avatarUrl) {
        public static UserView of(User u) {
            return new UserView(u.getId(), u.getEmail(), u.getNickname(),
                    u.getMajor(), u.getGrade(), u.getDorm(), u.getCredit(),
                    u.getRole(), u.getStatus(), u.getAvatarUrl());
        }
    }

    /** 管理后台用户行（含角色/状态/注册时间，不含密码哈希） */
    public record AdminUserView(Long id, String email, String nickname, String major,
                                Integer grade, String dorm, Integer credit,
                                String role, String status, LocalDateTime createdAt,
                                String avatarUrl) {
        public static AdminUserView of(User u) {
            return new AdminUserView(u.getId(), u.getEmail(), u.getNickname(),
                    u.getMajor(), u.getGrade(), u.getDorm(), u.getCredit(),
                    u.getRole(), u.getStatus(), u.getCreatedAt(), u.getAvatarUrl());
        }
    }

    /** 管理后台书籍行（含卖家邮箱，便于定位违规发布） */
    public record AdminBookView(Long id, String title, String author, String category,
                                BigDecimal price, String condition, String status,
                                Long sellerId, String sellerNickname, String sellerEmail,
                                List<String> imageUrls, LocalDateTime createdAt,
                                String edition, String defect) {
        public static AdminBookView of(Book b) {
            return new AdminBookView(b.getId(), b.getTitle(), b.getAuthor(), b.getCategory(),
                    b.getPrice(), b.getCondition(), b.getStatus(),
                    b.getSeller().getId(), b.getSeller().getNickname(), b.getSeller().getEmail(),
                    b.getImageUrls(), b.getCreatedAt(), b.getEdition(), b.getDefect());
        }
    }

    public record AuditLogView(Long id, Long adminId, String adminEmail, String action,
                               String targetType, Long targetId, String detail,
                               LocalDateTime createdAt) {
        public static AuditLogView of(AdminAuditLog a) {
            return new AuditLogView(a.getId(), a.getAdminId(), a.getAdminEmail(), a.getAction(),
                    a.getTargetType(), a.getTargetId(), a.getDetail(), a.getCreatedAt());
        }
    }

    public record AuthView(String token, UserView user) {}

    public record SendCodeView(String message, String demoCode, int expireMinutes) {}

    public record BookView(Long id, String title, String author, String isbn, String category,
                           BigDecimal price, BigDecimal origPrice, String condition, String course,
                           String major, Integer semester, String tradePlace, String description,
                           String status, Long sellerId, String sellerNickname, Integer sellerCredit,
                           List<String> imageUrls, LocalDateTime createdAt,
                           String edition, String defect, String sellerAvatarUrl) {
        public static BookView of(Book b) {
            return new BookView(b.getId(), b.getTitle(), b.getAuthor(), b.getIsbn(), b.getCategory(),
                    b.getPrice(), b.getOrigPrice(), b.getCondition(), b.getCourse(), b.getMajor(),
                    b.getSemester(), b.getTradePlace(), b.getDescription(), b.getStatus(),
                    b.getSeller().getId(), b.getSeller().getNickname(), b.getSeller().getCredit(),
                    b.getImageUrls(), b.getCreatedAt(),
                    b.getEdition(), b.getDefect(), b.getSeller().getAvatarUrl());
        }
    }

    /** 图片上传结果：url 为 OSS 公网地址，storage 标注存储方式。 */
    public record UploadView(String url, String storage) {}

    /** expiresAt：下单后 48 小时，未完成自动取消（按 createdAt+48h 计算）。 */
    public record OrderView(Long id, Long bookId, String bookTitle, BigDecimal price,
                            Long buyerId, String buyerNickname, Long sellerId, String sellerNickname,
                            String status, String tradePlace, String tradeTime,
                            boolean reviewedByMe, LocalDateTime createdAt,
                            LocalDateTime expiresAt) {}

    /** warning：防诈骗提醒（涉及站外联系/提前付款等关键词时非空，不拦截发送）。 */
    public record MessageView(Long id, Long senderId, String senderNickname,
                              Long receiverId, Long bookId, String content,
                              Boolean read, LocalDateTime createdAt, String warning) {
        public static MessageView of(Message m, String warning) {
            return new MessageView(m.getId(), m.getSender().getId(), m.getSender().getNickname(),
                    m.getReceiver().getId(), m.getBookId(), m.getContent(), m.getRead(),
                    m.getCreatedAt(), warning);
        }
    }

    public record ConversationView(Long peerId, String peerNickname, String lastContent,
                                   LocalDateTime lastTime, long unread) {}

    public record ReviewView(Long id, Long orderId, Long reviewerId, String reviewerNickname,
                             Long revieweeId, Integer rating, String content,
                             LocalDateTime createdAt) {
        public static ReviewView of(Review r) {
            return new ReviewView(r.getId(), r.getOrder().getId(), r.getReviewer().getId(),
                    r.getReviewer().getNickname(), r.getReviewee().getId(), r.getRating(),
                    r.getContent(), r.getCreatedAt());
        }
    }

    /** 收藏切换结果：favorited=true 已收藏，false 已取消收藏。 */
    public record FavoriteToggleView(boolean favorited) {}

    /** 愿望单行：matchedCount 为当前在售且匹配（ISBN 相同或书名包含）的书籍数。 */
    public record WishlistView(Long id, String isbn, String title, String keyword,
                               LocalDateTime createdAt, long matchedCount) {
        public static WishlistView of(Wishlist w, long matchedCount) {
            return new WishlistView(w.getId(), w.getIsbn(), w.getTitle(), w.getKeyword(),
                    w.getCreatedAt(), matchedCount);
        }
    }

    /**
     * ISBN 查询结果：found=false 时其余信息字段为 null，
     * message 说明原因，前端提示用户手动填写。
     */
    public record IsbnView(boolean found, String isbn, String title, String author,
                           String publisher, String edition, BigDecimal origPrice,
                           String coverUrl, String source, String message) {}

    /** 卖家主页：avgRating 无评价时为 null。 */
    public record SellerView(Long id, String nickname, String avatarUrl, String major,
                             Integer grade, String dorm, Integer credit,
                             LocalDateTime createdAt, long soldCount, long onSaleCount,
                             long reviewCount, Double avgRating,
                             List<BookView> books, List<ReviewView> reviews) {}

    /** 举报行：targetLabel 为被举报书籍书名/用户昵称，便于管理员定位。 */
    public record ReportView(Long id, Long reporterId, String reporterNickname,
                             String targetType, Long targetId, String targetLabel,
                             String reason, String detail, String status,
                             LocalDateTime createdAt, Long handledBy,
                             LocalDateTime handledAt) {
        public static ReportView of(Report r, String targetLabel) {
            return new ReportView(r.getId(), r.getReporter().getId(),
                    r.getReporter().getNickname(), r.getTargetType(), r.getTargetId(),
                    targetLabel, r.getReason(), r.getDetail(), r.getStatus(),
                    r.getCreatedAt(), r.getHandledBy(), r.getHandledAt());
        }
    }

    /** 专业字典分组：GET /api/majors 返回 [{college, majors:[...]}]。 */
    public record MajorGroupView(String college, List<String> majors) {}
}
