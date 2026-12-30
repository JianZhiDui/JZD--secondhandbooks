package com.campus.books.repository;

import com.campus.books.entity.Wishlist;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;

public interface WishlistRepository extends JpaRepository<Wishlist, Long> {
    List<Wishlist> findByUserIdOrderByIdDesc(Long userId);

    /** 新书发布匹配提醒：除卖家本人外全部愿望单（校园规模全表扫描可接受）。 */
    @Query("select w from Wishlist w where w.user.id<>:userId")
    List<Wishlist> findByUserIdNot(@Param("userId") Long userId);
}
