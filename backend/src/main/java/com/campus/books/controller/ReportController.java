package com.campus.books.controller;

import com.campus.books.dto.Dtos.ReportRequest;
import com.campus.books.dto.Dtos.ReportView;
import com.campus.books.security.AuthInterceptor;
import com.campus.books.service.ReportService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 用户举报（v7）：举报书籍/用户，需登录；管理员在 /api/admin/reports 处理。 */
@RestController
@RequestMapping("/api/reports")
public class ReportController {
    private final ReportService reports;

    public ReportController(ReportService reports) { this.reports = reports; }

    @PostMapping
    public ReportView create(HttpServletRequest req,
                             @Valid @RequestBody ReportRequest body) {
        return reports.create(AuthInterceptor.currentUserId(req), body);
    }
}
