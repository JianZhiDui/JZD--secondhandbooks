package com.campus.books.service;

import com.campus.books.dto.Dtos.ReportRequest;
import com.campus.books.dto.Dtos.ReportView;
import com.campus.books.entity.Book;
import com.campus.books.entity.Report;
import com.campus.books.entity.User;
import com.campus.books.repository.BookRepository;
import com.campus.books.repository.ReportRepository;
import com.campus.books.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 用户举报（v7）：举报书籍发布或用户，管理员在后台处理（见 AdminService）。
 * 同一用户对同一对象已有待处理举报时不重复受理。
 */
@Service
public class ReportService {
    private final ReportRepository reports;
    private final BookRepository books;
    private final UserRepository users;
    private final AuthService auth;

    public ReportService(ReportRepository reports, BookRepository books,
                         UserRepository users, AuthService auth) {
        this.reports = reports; this.books = books;
        this.users = users; this.auth = auth;
    }

    @Transactional
    public ReportView create(Long reporterId, ReportRequest req) {
        User reporter = auth.requireUser(reporterId);
        String targetType = req.targetType() == null ? ""
                : req.targetType().trim().toUpperCase();
        String targetLabel;
        if ("BOOK".equals(targetType)) {
            Book book = books.findById(req.targetId())
                    .filter(b -> !"DELETED".equals(b.getStatus()))
                    .orElseThrow(() -> new IllegalArgumentException("被举报的书籍不存在"));
            if (book.getSeller().getId().equals(reporterId)) {
                throw new IllegalArgumentException("不能举报自己发布的书");
            }
            targetLabel = book.getTitle();
        } else if ("USER".equals(targetType)) {
            if (req.targetId().equals(reporterId)) {
                throw new IllegalArgumentException("不能举报自己");
            }
            User target = users.findById(req.targetId())
                    .filter(u -> !"DELETED".equals(u.getStatus()))
                    .orElseThrow(() -> new IllegalArgumentException("被举报的用户不存在"));
            targetLabel = target.getNickname();
        } else {
            throw new IllegalArgumentException("举报类型不正确，应为 BOOK 或 USER");
        }
        if (reports.existsByReporterIdAndTargetTypeAndTargetIdAndStatus(
                reporterId, targetType, req.targetId(), "PENDING")) {
            throw new IllegalArgumentException("你已经举报过，管理员处理中，请勿重复举报");
        }
        Report r = new Report();
        r.setReporter(reporter);
        r.setTargetType(targetType);
        r.setTargetId(req.targetId());
        r.setReason(req.reason().trim());
        r.setDetail(req.detail() == null || req.detail().isBlank()
                ? null : req.detail().trim());
        r.setStatus("PENDING");
        return ReportView.of(reports.save(r), targetLabel);
    }

    /** 被举报对象展示名：书名/昵称，对象已删则给出说明。 */
    public String targetLabel(Report r) {
        if ("BOOK".equals(r.getTargetType())) {
            return books.findById(r.getTargetId())
                    .map(Book::getTitle).orElse("（书籍已删除）");
        }
        return users.findById(r.getTargetId())
                .map(User::getNickname).orElse("（用户已删除）");
    }
}
