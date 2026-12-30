package com.campus.books.repository;

import com.campus.books.entity.Review;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface ReviewRepository extends JpaRepository<Review, Long> {
    List<Review> findByRevieweeIdOrderByIdDesc(Long revieweeId);
    boolean existsByOrderIdAndReviewerId(Long orderId, Long reviewerId);
}
