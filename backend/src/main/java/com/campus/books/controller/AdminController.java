package com.campus.books.controller;

import com.campus.books.dto.Dtos.AdminBookView;
import com.campus.books.dto.Dtos.AdminUserView;
import com.campus.books.dto.Dtos.AuditLogView;
import com.campus.books.dto.Dtos.ReportView;
import com.campus.books.security.AuthInterceptor;
import com.campus.books.service.AdminService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 管理后台接口（全部需登录且为管理员，普通用户返回 403）：
 * 书籍搜/下架/删除、用户搜/禁用/解禁/删除、操作审计记录。
 */
@RestController
@RequestMapping("/api/admin")
public class AdminController {
    private final AdminService admin;

    public AdminController(AdminService admin) { this.admin = admin; }

    @GetMapping("/books")
    public List<AdminBookView> books(HttpServletRequest req,
                                     @RequestParam(required = false) String keyword,
                                     @RequestParam(required = false) String status) {
        return admin.listBooks(AuthInterceptor.currentUserId(req), keyword, status);
    }

    @PostMapping("/books/{id}/offline")
    public AdminBookView offlineBook(HttpServletRequest req, @PathVariable Long id) {
        return admin.offlineBook(AuthInterceptor.currentUserId(req), id);
    }

    @DeleteMapping("/books/{id}")
    public Map<String, String> deleteBook(HttpServletRequest req, @PathVariable Long id) {
        admin.deleteBook(AuthInterceptor.currentUserId(req), id);
        return Map.of("message", "发布已删除，未完成订单已取消");
    }

    @GetMapping("/users")
    public List<AdminUserView> users(HttpServletRequest req,
                                     @RequestParam(required = false) String keyword,
                                     @RequestParam(required = false) String status) {
        return admin.listUsers(AuthInterceptor.currentUserId(req), keyword, status);
    }

    @PostMapping("/users/{id}/disable")
    public AdminUserView disableUser(HttpServletRequest req, @PathVariable Long id) {
        return admin.disableUser(AuthInterceptor.currentUserId(req), id);
    }

    @PostMapping("/users/{id}/enable")
    public AdminUserView enableUser(HttpServletRequest req, @PathVariable Long id) {
        return admin.enableUser(AuthInterceptor.currentUserId(req), id);
    }

    @DeleteMapping("/users/{id}")
    public Map<String, String> deleteUser(HttpServletRequest req, @PathVariable Long id) {
        admin.deleteUser(AuthInterceptor.currentUserId(req), id);
        return Map.of("message", "用户已删除，订单记录保留审计");
    }

    /** 举报列表（v7）：status 可选 PENDING/RESOLVED/DISMISSED */
    @GetMapping("/reports")
    public List<ReportView> reports(HttpServletRequest req,
                                    @RequestParam(required = false) String status) {
        return admin.listReports(AuthInterceptor.currentUserId(req), status);
    }

    /** 标记举报已处理（写审计） */
    @PostMapping("/reports/{id}/resolve")
    public ReportView resolveReport(HttpServletRequest req, @PathVariable Long id) {
        return admin.resolveReport(AuthInterceptor.currentUserId(req), id);
    }

    /** 驳回举报（写审计） */
    @PostMapping("/reports/{id}/dismiss")
    public ReportView dismissReport(HttpServletRequest req, @PathVariable Long id) {
        return admin.dismissReport(AuthInterceptor.currentUserId(req), id);
    }

    @GetMapping("/audit-logs")
    public List<AuditLogView> auditLogs(HttpServletRequest req) {
        return admin.listAuditLogs(AuthInterceptor.currentUserId(req));
    }
}
