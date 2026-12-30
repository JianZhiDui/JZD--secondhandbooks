package com.campus.books.controller;

import com.campus.books.dto.Dtos.UploadView;
import com.campus.books.security.AuthInterceptor;
import com.campus.books.service.OssStorageService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * 图片上传接口（需登录，AuthInterceptor 默认拦截 /api/** 的非公开路径）。
 * 发布书籍时前端先逐张调本接口拿到 OSS 公网 URL，
 * 再把 URL 列表（最多 2 张）随 BookRequest.imageUrls 一起提交入库。
 */
@RestController
@RequestMapping("/api/uploads")
public class UploadController {
    private final OssStorageService oss;

    public UploadController(OssStorageService oss) { this.oss = oss; }

    /** 上传一张书籍实拍图（jpg/png/webp，单张 ≤10MB），返回 OSS 公网 URL。 */
    @PostMapping("/book-image")
    public UploadView uploadBookImage(HttpServletRequest req,
                                      @RequestParam("file") MultipartFile file) {
        Long userId = AuthInterceptor.currentUserId(req);
        String url = oss.uploadBookImage(file, userId);
        return new UploadView(url, "aliyun-oss");
    }

    /**
     * 上传头像（v7，jpg/png/webp，单张 ≤10MB），返回 OSS 公网 URL；
     * 前端拿到 URL 后再调 PUT /api/auth/profile 的 avatarUrl 保存。
     */
    @PostMapping("/avatar")
    public UploadView uploadAvatar(HttpServletRequest req,
                                   @RequestParam("file") MultipartFile file) {
        Long userId = AuthInterceptor.currentUserId(req);
        String url = oss.uploadAvatar(file, userId);
        return new UploadView(url, "aliyun-oss");
    }
}
