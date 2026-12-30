package com.campus.books.repository;

import com.campus.books.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByEmail(String email);
    boolean existsByEmail(String email);

    /** 管理员用户管理：按邮箱/昵称搜索，可按状态筛选 */
    @Query("select u from User u where " +
           "(:status is null or u.status=:status) " +
           "and (:keyword is null or u.email like concat('%',:keyword,'%') " +
           "     or u.nickname like concat('%',:keyword,'%')) " +
           "order by u.id desc")
    List<User> adminSearch(@Param("keyword") String keyword,
                           @Param("status") String status);
}
