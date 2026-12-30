package com.campus.books.controller;

import com.campus.books.dto.Dtos.WishlistRequest;
import com.campus.books.dto.Dtos.WishlistView;
import com.campus.books.security.AuthInterceptor;
import com.campus.books.service.WishlistService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/** 愿望单/求购（v7），全部需登录；新书匹配时站内消息提醒。 */
@RestController
@RequestMapping("/api/wishlist")
public class WishlistController {
    private final WishlistService wishlists;

    public WishlistController(WishlistService wishlists) { this.wishlists = wishlists; }

    @GetMapping
    public List<WishlistView> mine(HttpServletRequest req) {
        return wishlists.mine(AuthInterceptor.currentUserId(req));
    }

    @PostMapping
    public WishlistView create(HttpServletRequest req,
                               @Valid @RequestBody WishlistRequest body) {
        return wishlists.create(AuthInterceptor.currentUserId(req), body);
    }

    @DeleteMapping("/{id}")
    public Map<String, String> delete(HttpServletRequest req, @PathVariable Long id) {
        wishlists.delete(AuthInterceptor.currentUserId(req), id);
        return Map.of("message", "愿望单已删除");
    }
}
