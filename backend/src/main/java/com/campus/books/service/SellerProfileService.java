package com.campus.books.service;

import com.campus.books.dto.Dtos.BookView;
import com.campus.books.dto.Dtos.ReviewView;
import com.campus.books.dto.Dtos.SellerView;
import com.campus.books.entity.Review;
import com.campus.books.entity.User;
import com.campus.books.repository.BookRepository;
import com.campus.books.repository.ReviewRepository;
import com.campus.books.repository.UserRepository;
import com.campus.books.security.NotFoundException;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/**
 * 卖家主页（v7）：登录后可看。禁用/删除用户一律 404，不对外展示。
 */
@Service
public class SellerProfileService {
    private final UserRepository users;
    private final BookRepository books;
    private final ReviewRepository reviews;
    private final AuthService auth;

    public SellerProfileService(UserRepository users, BookRepository books,
                                ReviewRepository reviews, AuthService auth) {
        this.users = users; this.books = books;
        this.reviews = reviews; this.auth = auth;
    }

    public SellerView profile(Long viewerId, Long sellerId) {
        auth.requireUser(viewerId);
        User seller = users.findById(sellerId)
                .filter(User::isActive)
                .orElseThrow(() -> new NotFoundException("用户不存在或已停用"));

        List<Review> received = reviews.findByRevieweeIdOrderByIdDesc(sellerId);
        Double avgRating = null;
        if (!received.isEmpty()) {
            double avg = received.stream().mapToInt(Review::getRating).average().orElse(0);
            avgRating = BigDecimal.valueOf(avg)
                    .setScale(1, RoundingMode.HALF_UP).doubleValue();
        }
        List<BookView> onSale = books
                .findBySellerIdAndStatusOrderByIdDesc(sellerId, "ON_SALE")
                .stream().map(BookView::of).toList();
        List<ReviewView> reviewViews = received.stream()
                .limit(50).map(ReviewView::of).toList();

        return new SellerView(seller.getId(), seller.getNickname(), seller.getAvatarUrl(),
                seller.getMajor(), seller.getGrade(), seller.getDorm(), seller.getCredit(),
                seller.getCreatedAt(),
                books.countBySellerIdAndStatus(sellerId, "SOLD"),
                books.countBySellerIdAndStatus(sellerId, "ON_SALE"),
                received.size(), avgRating, onSale, reviewViews);
    }
}
