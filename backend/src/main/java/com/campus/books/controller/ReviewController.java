package com.campus.books.controller;

import com.campus.books.dto.Dtos.ReviewRequest;
import com.campus.books.dto.Dtos.ReviewView;
import com.campus.books.security.AuthInterceptor;
import com.campus.books.service.ReviewService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** 评价信用分：完成订单后评价；查看某人收到的评价公开。 */
@RestController
@RequestMapping("/api/reviews")
public class ReviewController {
    private final ReviewService reviews;

    public ReviewController(ReviewService reviews) { this.reviews = reviews; }

    @PostMapping
    public ReviewView create(HttpServletRequest req,
                             @Valid @RequestBody ReviewRequest body) {
        return reviews.create(AuthInterceptor.currentUserId(req), body);
    }

    @GetMapping("/user/{userId}")
    public List<ReviewView> byUser(@PathVariable Long userId) {
        return reviews.byUser(userId);
    }
}
