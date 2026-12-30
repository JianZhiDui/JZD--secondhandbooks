package com.campus.books.repository;

import com.campus.books.entity.Book;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;
import java.util.Optional;

public interface BookRepository extends JpaRepository<Book, Long> {
    List<Book> findByStatusOrderByIdDesc(String status);

    /** ISBN 沉淀库：查平台发布过的同 ISBN 书（任意状态除已删除），最新一条 */
    Optional<Book> findFirstByIsbnAndStatusNotOrderByIdDesc(String isbn, String status);
    List<Book> findBySellerIdOrderByIdDesc(Long sellerId);
    List<Book> findBySellerIdAndStatusOrderByIdDesc(Long sellerId, String status);

    /** 卖家主页统计：在售/已售数量 */
    long countBySellerIdAndStatus(Long sellerId, String status);

    /** 同 ISBN 比价：其他在售书籍按价格升序 */
    @Query("select b from Book b where b.isbn=:isbn and b.status=:status " +
           "and b.id<>:id order by b.price asc, b.id asc")
    List<Book> findByIsbnAndStatusAndIdNotOrderByPriceAscIdAsc(
            @Param("isbn") String isbn, @Param("status") String status,
            @Param("id") Long id);

    /**
     * 愿望单匹配数：ISBN 相同，或书名与愿望书名互为包含，或书名包含关键词。
     * 与 WishlistService.matches 的 Java 判断保持一致。
     */
    @Query("select count(b) from Book b where b.status='ON_SALE' and (" +
           "(:isbn is not null and b.isbn=:isbn) " +
           "or (:title is not null and (lower(b.title) like concat('%',lower(:title),'%') " +
           "    or lower(:title) like concat('%',lower(b.title),'%'))) " +
           "or (:keyword is not null and lower(b.title) like concat('%',lower(:keyword),'%')))")
    long countWishlistMatches(@Param("isbn") String isbn,
                              @Param("title") String title,
                              @Param("keyword") String keyword);

    /** 管理员书籍管理：全部状态可查（默认不含已删除），关键词匹配书名/作者/卖家邮箱/昵称 */
    @Query("select b from Book b join b.seller s where " +
           "(:status is null or b.status=:status) " +
           "and (:status is not null or b.status<>'DELETED') " +
           "and (:keyword is null or b.title like concat('%',:keyword,'%') " +
           "     or b.author like concat('%',:keyword,'%') " +
           "     or s.email like concat('%',:keyword,'%') " +
           "     or s.nickname like concat('%',:keyword,'%')) " +
           "order by b.id desc")
    List<Book> adminSearch(@Param("keyword") String keyword,
                           @Param("status") String status);
    // 课表匹配：按专业+学期推荐本学期教材
    List<Book> findByMajorAndSemesterAndStatusOrderByIdDesc(String major, Integer semester, String status);

    /** 搜索筛选：分类、关键词（书名/作者/课程/ISBN）、价格区间，全部可选 */
    @Query("select b from Book b where b.status='ON_SALE' " +
           "and (:category is null or b.category=:category) " +
           "and (:keyword is null or b.title like concat('%',:keyword,'%') " +
           "     or b.author like concat('%',:keyword,'%') " +
           "     or b.course like concat('%',:keyword,'%') " +
           "     or b.isbn like concat('%',:keyword,'%')) " +
           "and (:minPrice is null or b.price>=:minPrice) " +
           "and (:maxPrice is null or b.price<=:maxPrice) " +
           "order by b.id desc")
    List<Book> search(@Param("category") String category,
                      @Param("keyword") String keyword,
                      @Param("minPrice") java.math.BigDecimal minPrice,
                      @Param("maxPrice") java.math.BigDecimal maxPrice);
}
