package com.campus.books.controller;

import com.campus.books.dto.Dtos.SellerView;
import com.campus.books.security.AuthInterceptor;
import com.campus.books.service.SellerProfileService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 卖家主页（v7）：登录后可看，禁用/删除用户返回 404。 */
@RestController
@RequestMapping("/api/users")
public class UserController {
    private final SellerProfileService profiles;

    public UserController(SellerProfileService profiles) { this.profiles = profiles; }

    @GetMapping("/{id}/profile")
    public SellerView profile(HttpServletRequest req, @PathVariable Long id) {
        return profiles.profile(AuthInterceptor.currentUserId(req), id);
    }
}
