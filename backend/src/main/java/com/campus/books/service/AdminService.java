package com.campus.books.service;

import com.campus.books.dto.Dtos.AdminBookView;
import com.campus.books.dto.Dtos.AdminUserView;
import com.campus.books.dto.Dtos.AuditLogView;
import com.campus.books.dto.Dtos.ReportView;
import com.campus.books.entity.AdminAuditLog;
import com.campus.books.entity.Book;
import com.campus.books.entity.Order;
import com.campus.books.entity.Report;
import com.campus.books.entity.User;
import com.campus.books.repository.AdminAuditLogRepository;
import com.campus.books.repository.BookRepository;
import com.campus.books.repository.MessageRepository;
import com.campus.books.repository.OrderRepository;
import com.campus.books.repository.ReportRepository;
import com.campus.books.repository.UserRepository;
import com.campus.books.repository.VerificationCodeRepository;
import com.campus.books.security.ForbiddenException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * 管理后台：删违规发布、禁用/删除用户。
 * 全部接口先校验管理员角色（普通用户 403），每次操作写审计日志。
 * 删除一律软删除：书籍/用户行保留，订单与评价不断链，审计可追溯；
 * 聊天记录在删用户时清理，密码哈希随机化使原密码立即失效。
 */
@Service
public class AdminService {
    private final UserRepository users;
    private final BookRepository books;
    private final OrderRepository orders;
    private final MessageRepository messages;
    private final VerificationCodeRepository codes;
    private final AdminAuditLogRepository auditLogs;
    private final ReportRepository reports;
    private final ReportService reportService;
    private final AuthService auth;
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();

    public AdminService(UserRepository users, BookRepository books, OrderRepository orders,
                        MessageRepository messages, VerificationCodeRepository codes,
                        AdminAuditLogRepository auditLogs, ReportRepository reports,
                        ReportService reportService, AuthService auth) {
        this.users = users; this.books = books; this.orders = orders;
        this.messages = messages; this.codes = codes;
        this.auditLogs = auditLogs; this.reports = reports;
        this.reportService = reportService; this.auth = auth;
    }

    /** 管理员校验：已登录但非管理员返回 403（前端隐藏入口只是体验，权限以这里为准）。 */
    public User requireAdmin(Long userId) {
        User u = auth.requireUser(userId);
        if (!u.isAdmin()) {
            throw new ForbiddenException("无管理员权限");
        }
        return u;
    }

    // ---------- 书籍管理 ----------

    public List<AdminBookView> listBooks(Long adminId, String keyword, String status) {
        requireAdmin(adminId);
        return books.adminSearch(blankToNull(keyword), blankToNull(status))
                .stream().map(AdminBookView::of).toList();
    }

    /** 管理员下架违规发布（已下单锁定的需先删发布取消订单，或等交易结束）。 */
    @Transactional
    public AdminBookView offlineBook(Long adminId, Long bookId) {
        User admin = requireAdmin(adminId);
        Book b = requireBook(bookId);
        if (!"ON_SALE".equals(b.getStatus())) {
            throw new IllegalArgumentException("只有在售书籍能下架，当前状态：" + b.getStatus());
        }
        b.setStatus("OFFLINE");
        books.save(b);
        audit(admin, "OFFLINE_BOOK", "BOOK", b.getId(),
                "下架《" + b.getTitle() + "》（卖家 " + b.getSeller().getEmail() + "）");
        return AdminBookView.of(b);
    }

    /**
     * 管理员删除违规发布：软删除（状态 DELETED，前台搜不到、详情打不开），
     * 未完成订单一并取消；订单行保留作审计。
     */
    @Transactional
    public void deleteBook(Long adminId, Long bookId) {
        User admin = requireAdmin(adminId);
        Book b = requireBook(bookId);
        if ("DELETED".equals(b.getStatus())) {
            throw new IllegalArgumentException("这本书已经被删除了");
        }
        int cancelled = cancelOpenOrders(orders.findByBookIdOrderByIdDesc(bookId));
        String detail = "删除《" + b.getTitle() + "》（卖家 " + b.getSeller().getEmail()
                + "，原状态 " + b.getStatus() + "，取消未完成订单 " + cancelled + " 笔）";
        b.setStatus("DELETED");
        books.save(b);
        audit(admin, "DELETE_BOOK", "BOOK", b.getId(), detail);
    }

    // ---------- 用户管理 ----------

    public List<AdminUserView> listUsers(Long adminId, String keyword, String status) {
        requireAdmin(adminId);
        return users.adminSearch(blankToNull(keyword), blankToNull(status))
                .stream().map(AdminUserView::of).toList();
    }

    /** 禁用用户：不能登录、旧 token 失效，其在售书籍一并下架。 */
    @Transactional
    public AdminUserView disableUser(Long adminId, Long userId) {
        User admin = requireAdmin(adminId);
        User target = requireTarget(admin, userId);
        if (!target.isActive()) {
            throw new IllegalArgumentException("该用户当前状态不能禁用：" + target.getStatus());
        }
        target.setStatus("DISABLED");
        users.save(target);
        int offlined = 0;
        for (Book b : books.findBySellerIdAndStatusOrderByIdDesc(userId, "ON_SALE")) {
            b.setStatus("OFFLINE");
            books.save(b);
            offlined++;
        }
        audit(admin, "DISABLE_USER", "USER", target.getId(),
                "禁用 " + target.getEmail() + "（" + target.getNickname()
                        + "），下架其在售书籍 " + offlined + " 本");
        return AdminUserView.of(target);
    }

    /** 解除禁用（书籍保持下架，需用户自己重新上架）。 */
    @Transactional
    public AdminUserView enableUser(Long adminId, Long userId) {
        User admin = requireAdmin(adminId);
        User target = requireTarget(admin, userId);
        if (!"DISABLED".equals(target.getStatus())) {
            throw new IllegalArgumentException("该用户不是禁用状态");
        }
        target.setStatus("ACTIVE");
        users.save(target);
        audit(admin, "ENABLE_USER", "USER", target.getId(),
                "解除禁用 " + target.getEmail() + "（" + target.getNickname() + "）");
        return AdminUserView.of(target);
    }

    /**
     * 删除用户账户（软删除保留订单审计）：
     * 未完成订单取消（他买的书恢复在售、他卖的书一并删除），
     * 其在售/下架/锁定书籍删除、已售书籍保留，聊天与验证码清理，
     * 密码哈希随机化。同邮箱不能重新注册（审计保留），如需恢复改数据库 status。
     */
    @Transactional
    public void deleteUser(Long adminId, Long userId) {
        User admin = requireAdmin(adminId);
        User target = requireTarget(admin, userId);
        if ("DELETED".equals(target.getStatus())) {
            throw new IllegalArgumentException("该用户已经被删除了");
        }
        int cancelled = 0;
        for (Order o : orders.findByPartyId(userId)) {
            if ("NEGOTIATING".equals(o.getStatus()) || "MEETING".equals(o.getStatus())) {
                o.setStatus("CANCELLED");
                orders.save(o);
                cancelled++;
                Book b = o.getBook();
                // 他是买家：书恢复在售（卖家还在）；他是卖家：书随下面一并删除
                if (o.getBuyer().getId().equals(userId) && "RESERVED".equals(b.getStatus())) {
                    b.setStatus("ON_SALE");
                    books.save(b);
                }
            }
        }
        int deletedBooks = 0;
        for (Book b : books.findBySellerIdOrderByIdDesc(userId)) {
            if (!"SOLD".equals(b.getStatus()) && !"DELETED".equals(b.getStatus())) {
                b.setStatus("DELETED");
                books.save(b);
                deletedBooks++;
            }
        }
        messages.deleteByPartyId(userId);
        codes.deleteByEmail(target.getEmail());
        String detail = "删除用户 " + target.getEmail() + "（" + target.getNickname()
                + "），取消未完成订单 " + cancelled + " 笔，删除其发布 " + deletedBooks + " 本";
        target.setStatus("DELETED");
        target.setDeletedAt(LocalDateTime.now());
        target.setPasswordHash(encoder.encode(UUID.randomUUID().toString()));
        users.save(target);
        audit(admin, "DELETE_USER", "USER", target.getId(), detail);
    }

    // ---------- 举报处理（v7） ----------

    /** 举报列表：status 可选 PENDING/RESOLVED/DISMISSED，不传查全部。 */
    public List<ReportView> listReports(Long adminId, String status) {
        requireAdmin(adminId);
        String st = blankToNull(status);
        List<Report> list;
        if (st == null) {
            list = reports.findAllByOrderByIdDesc();
        } else {
            String normalized = st.toUpperCase();
            if (!List.of("PENDING", "RESOLVED", "DISMISSED").contains(normalized)) {
                throw new IllegalArgumentException(
                        "举报状态不正确，应为 PENDING/RESOLVED/DISMISSED");
            }
            list = reports.findByStatusOrderByIdDesc(normalized);
        }
        return list.stream()
                .map(r -> ReportView.of(r, reportService.targetLabel(r)))
                .toList();
    }

    /** 标记举报已处理（违规属实并已处置），写审计。 */
    @Transactional
    public ReportView resolveReport(Long adminId, Long reportId) {
        return handleReport(adminId, reportId, "RESOLVED", "RESOLVE_REPORT");
    }

    /** 驳回举报（不属实/无需处理），写审计。 */
    @Transactional
    public ReportView dismissReport(Long adminId, Long reportId) {
        return handleReport(adminId, reportId, "DISMISSED", "DISMISS_REPORT");
    }

    private ReportView handleReport(Long adminId, Long reportId,
                                    String newStatus, String action) {
        User admin = requireAdmin(adminId);
        Report r = reports.findById(reportId)
                .orElseThrow(() -> new IllegalArgumentException("举报不存在"));
        if (!"PENDING".equals(r.getStatus())) {
            throw new IllegalArgumentException("这条举报已经处理过了，当前状态：" + r.getStatus());
        }
        r.setStatus(newStatus);
        r.setHandledBy(admin.getId());
        r.setHandledAt(LocalDateTime.now());
        reports.save(r);
        audit(admin, action, "REPORT", r.getId(),
                ("RESOLVED".equals(newStatus) ? "处理" : "驳回") + "举报 #"
                        + r.getId() + "（" + r.getTargetType() + " "
                        + reportService.targetLabel(r) + "，原因：" + r.getReason() + "）");
        return ReportView.of(r, reportService.targetLabel(r));
    }

    // ---------- 审计 ----------

    public List<AuditLogView> listAuditLogs(Long adminId) {
        requireAdmin(adminId);
        return auditLogs.findTop100ByOrderByIdDesc().stream().map(AuditLogView::of).toList();
    }

    // ---------- 内部 ----------

    private Book requireBook(Long bookId) {
        return books.findById(bookId)
                .orElseThrow(() -> new IllegalArgumentException("书籍不存在"));
    }

    /** 不能禁用/删除自己，也不能动其他管理员。 */
    private User requireTarget(User admin, Long userId) {
        if (admin.getId().equals(userId)) {
            throw new IllegalArgumentException("不能对自己执行该操作");
        }
        User target = users.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("用户不存在"));
        if (target.isAdmin()) {
            throw new IllegalArgumentException("不能禁用或删除管理员账号");
        }
        return target;
    }

    private int cancelOpenOrders(List<Order> list) {
        int n = 0;
        for (Order o : list) {
            if ("NEGOTIATING".equals(o.getStatus()) || "MEETING".equals(o.getStatus())) {
                o.setStatus("CANCELLED");
                orders.save(o);
                n++;
            }
        }
        return n;
    }

    private void audit(User admin, String action, String targetType, Long targetId, String detail) {
        AdminAuditLog log = new AdminAuditLog();
        log.setAdminId(admin.getId());
        log.setAdminEmail(admin.getEmail());
        log.setAction(action);
        log.setTargetType(targetType);
        log.setTargetId(targetId);
        log.setDetail(detail);
        auditLogs.save(log);
    }

    private static String blankToNull(String s) {
        return (s == null || s.isBlank()) ? null : s.trim();
    }
}
