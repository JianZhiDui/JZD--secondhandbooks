package com.campus.books.controller;

import com.campus.books.dto.Dtos.BookView;
import com.campus.books.dto.Dtos.FavoriteToggleView;
import com.campus.books.security.AuthInterceptor;
import com.campus.books.service.LibraryService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/** 收藏与浏览历史（v7），全部需登录。 */
@RestController
public class LibraryController {
    private final LibraryService library;

    public LibraryController(LibraryService library) { this.library = library; }

    /** 收藏/取消收藏切换，返回 {favorited: boolean} */
    @PostMapping("/api/favorites/{bookId}/toggle")
    public FavoriteToggleView toggleFavorite(HttpServletRequest req,
                                             @PathVariable Long bookId) {
        return library.toggleFavorite(AuthInterceptor.currentUserId(req), bookId);
    }

    /** 我的收藏列表（最近收藏在前） */
    @GetMapping("/api/favorites")
    public List<BookView> favorites(HttpServletRequest req) {
        return library.myFavorites(AuthInterceptor.currentUserId(req));
    }

    /** 记录一次浏览（打开书籍详情时前端调用） */
    @PostMapping("/api/history/{bookId}")
    public Map<String, String> recordHistory(HttpServletRequest req,
                                             @PathVariable Long bookId) {
        library.recordHistory(AuthInterceptor.currentUserId(req), bookId);
        return Map.of("message", "已记录浏览");
    }

    /** 浏览历史列表（最近浏览在前，最多 50 条） */
    @GetMapping("/api/history")
    public List<BookView> history(HttpServletRequest req) {
        return library.myHistory(AuthInterceptor.currentUserId(req));
    }
}
