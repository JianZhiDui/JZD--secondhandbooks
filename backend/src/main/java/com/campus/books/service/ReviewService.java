package com.campus.books.service;

import com.campus.books.dto.Dtos.ReviewRequest;
import com.campus.books.dto.Dtos.ReviewView;
import com.campus.books.entity.Order;
import com.campus.books.entity.Review;
import com.campus.books.entity.User;
import com.campus.books.repository.ReviewRepository;
import com.campus.books.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 评价与信用分：完成订单后双方各评一次（1-5 星）。
 * 信用分调整：5星+2，4星+1，3星0，2星-3，1星-5，钳制 0-120。
 */
@Service
public class ReviewService {
    private final ReviewRepository reviews;
    private final UserRepository users;
    private final OrderService orderService;
    private final AuthService auth;

    public ReviewService(ReviewRepository reviews, UserRepository users,
                         OrderService orderService, AuthService auth) {
        this.reviews = reviews; this.users = users;
        this.orderService = orderService; this.auth = auth;
    }

    @Transactional
    public ReviewView create(Long reviewerId, ReviewRequest req) {
        Order order = orderService.requireOrder(req.orderId());
        OrderService.requireParty(order, reviewerId);
        if (!"DONE".equals(order.getStatus())) {
            throw new IllegalArgumentException("交易完成才能评价");
        }
        if (reviews.existsByOrderIdAndReviewerId(order.getId(), reviewerId)) {
            throw new IllegalArgumentException("你已经评价过这笔订单了");
        }
        User reviewer = auth.requireUser(reviewerId);
        User reviewee = order.getBuyer().getId().equals(reviewerId)
                ? order.getSeller() : order.getBuyer();

        Review r = new Review();
        r.setOrder(order);
        r.setReviewer(reviewer);
        r.setReviewee(reviewee);
        r.setRating(req.rating());
        r.setContent(req.content());
        reviews.save(r);

        int delta = switch (req.rating()) {
            case 5 -> 2;
            case 4 -> 1;
            case 3 -> 0;
            case 2 -> -3;
            default -> -5;
        };
        int credit = Math.max(0, Math.min(120, reviewee.getCredit() + delta));
        reviewee.setCredit(credit);
        users.save(reviewee);
        return ReviewView.of(r);
    }

    public List<ReviewView> byUser(Long userId) {
        return reviews.findByRevieweeIdOrderByIdDesc(userId).stream()
                .map(ReviewView::of).toList();
    }
}
