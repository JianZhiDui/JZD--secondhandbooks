package com.campus.books.repository;

import com.campus.books.entity.Order;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface OrderRepository extends JpaRepository<Order, Long> {
    List<Order> findByBuyerIdOrderByIdDesc(Long buyerId);
    List<Order> findBySellerIdOrderByIdDesc(Long sellerId);
    List<Order> findByBookIdOrderByIdDesc(Long bookId);

    /** 48 小时超时自动取消：查已过期的未完成订单 */
    List<Order> findByStatusInAndCreatedAtBefore(Collection<String> statuses,
                                                 LocalDateTime cutoff);

    /** 行锁查订单：定时任务与懒取消并发时防重复取消/重复通知 */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from Order o where o.id=:id")
    Optional<Order> findByIdForUpdate(@Param("id") Long id);

    /** 某用户参与的全部订单（管理员删用户时取消未完成订单用） */
    @Query("select o from Order o where o.buyer.id=:uid or o.seller.id=:uid order by o.id desc")
    List<Order> findByPartyId(@Param("uid") Long uid);
}
