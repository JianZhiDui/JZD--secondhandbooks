package com.campus.books.service;

import com.campus.books.dto.Dtos.BookRequest;
import com.campus.books.entity.Book;
import com.campus.books.entity.User;
import com.campus.books.repository.BookRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

@Service
public class BookService {
    /** 售价上限（元）：二手教材定价超过这个数直接拦截，防误填/乱价。 */
    static final BigDecimal MAX_PRICE = new BigDecimal("1000");

    private final BookRepository repo;
    private final AuthService auth;
    private final MajorService majors;
    private final WishlistService wishlists;

    public BookService(BookRepository repo, AuthService auth,
                       MajorService majors, WishlistService wishlists) {
        this.repo = repo; this.auth = auth;
        this.majors = majors; this.wishlists = wishlists;
    }

    public List<Book> search(String category, String keyword,
                             BigDecimal minPrice, BigDecimal maxPrice) {
        String cat = (category == null || category.isBlank() || "全部".equals(category)) ? null : category;
        String kw = (keyword == null || keyword.isBlank()) ? null : keyword.trim();
        return repo.search(cat, expandAlias(kw), minPrice, maxPrice);
    }

    /** 学生常用简称展开：搜「高数」能找到「高等数学」。 */
    static String expandAlias(String kw) {
        if (kw == null) return null;
        return switch (kw) {
            case "高数" -> "高等数学";
            case "线代" -> "线性代数";
            case "大物" -> "大学物理";
            case "计网" -> "计算机网络";
            case "数构" -> "数据结构";
            case "概率" -> "概率论";
            case "马原" -> "马克思主义基本原理";
            case "大英" -> "大学英语";
            default -> kw;
        };
    }

    /** 课表匹配：专业+学期 */
    public List<Book> matchTimetable(String major, Integer semester) {
        return repo.findByMajorAndSemesterAndStatusOrderByIdDesc(major, semester, "ON_SALE");
    }

    public Book detail(Long id) {
        Book b = repo.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("书籍不存在"));
        if ("DELETED".equals(b.getStatus())) {
            throw new IllegalArgumentException("书籍不存在");
        }
        return b;
    }

    /** 同 ISBN 比价：其他在售的同版书按价格升序；本书无 ISBN 返回空列表。 */
    public List<Book> compare(Long id) {
        Book b = detail(id);
        String isbn = IsbnService.normalizeIsbn(b.getIsbn());
        if (isbn == null) return List.of();
        return repo.findByIsbnAndStatusAndIdNotOrderByPriceAscIdAsc(isbn, "ON_SALE", id);
    }

    public List<Book> mine(Long sellerId) {
        return repo.findBySellerIdOrderByIdDesc(sellerId).stream()
                .filter(b -> !"DELETED".equals(b.getStatus())).toList();
    }

    @Transactional
    public Book publish(Long sellerId, BookRequest req) {
        User seller = auth.requireUser(sellerId);
        Book b = new Book();
        apply(b, req);
        b.setSeller(seller);
        b.setStatus("ON_SALE");
        Book saved = repo.save(b);
        // 愿望单匹配提醒（卖家本人除外，同一用户只发一条）
        wishlists.notifyMatches(saved);
        return saved;
    }

    @Transactional
    public Book update(Long sellerId, Long bookId, BookRequest req) {
        Book b = requireOwned(sellerId, bookId);
        if ("SOLD".equals(b.getStatus()) || "RESERVED".equals(b.getStatus())
                || "DELETED".equals(b.getStatus())) {
            throw new IllegalArgumentException("已下单/已售/已删除的书不能修改");
        }
        // 编辑旧书同样走 v7 完整校验（老数据缺版次/瑕疵/图片的需补齐才能保存）
        apply(b, req);
        return repo.save(b);
    }

    /** 下架/重新上架 */
    @Transactional
    public Book setOffline(Long sellerId, Long bookId, boolean offline) {
        Book b = requireOwned(sellerId, bookId);
        if ("SOLD".equals(b.getStatus()) || "RESERVED".equals(b.getStatus())
                || "DELETED".equals(b.getStatus())) {
            throw new IllegalArgumentException("已下单/已售/已删除的书不能上下架");
        }
        b.setStatus(offline ? "OFFLINE" : "ON_SALE");
        return repo.save(b);
    }

    private Book requireOwned(Long sellerId, Long bookId) {
        Book b = detail(bookId);
        if (!b.getSeller().getId().equals(sellerId)) {
            throw new IllegalArgumentException("只能操作自己发布的书");
        }
        return b;
    }

    /**
     * 发布/编辑共用校验（v7）：作者、原价>0、版次、成色、瑕疵必填，
     * 图片 1-2 张，售价 >0、不得高于原价、不得超过 1000 元，
     * 专业须在专业字典内或「其他：xxx」/「通用」。
     */
    private void apply(Book b, BookRequest r) {
        if (r.title() == null || r.title().isBlank()) {
            throw new IllegalArgumentException("书名不能为空");
        }
        if (r.author() == null || r.author().isBlank()) {
            throw new IllegalArgumentException("作者不能为空");
        }
        if (r.origPrice() == null || r.origPrice().compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("原价必须大于 0");
        }
        if (r.price() == null || r.price().compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("售价必须大于 0");
        }
        if (r.price().compareTo(r.origPrice()) > 0) {
            throw new IllegalArgumentException("售价不能高于原价，二手书请按原价以下定价");
        }
        if (r.price().compareTo(MAX_PRICE) > 0) {
            throw new IllegalArgumentException("售价不能超过 1000 元");
        }
        if (r.edition() == null || r.edition().isBlank()) {
            throw new IllegalArgumentException("版次不能为空，如「第七版」");
        }
        if (r.condition() == null || r.condition().isBlank()) {
            throw new IllegalArgumentException("成色不能为空");
        }
        if (r.defect() == null || r.defect().isBlank()) {
            throw new IllegalArgumentException("瑕疵说明不能为空，没有瑕疵请写「无明显瑕疵」");
        }
        List<String> urls = validateImageUrls(r.imageUrls());
        if (urls.isEmpty()) {
            throw new IllegalArgumentException("请至少上传 1 张书籍实拍图");
        }

        b.setTitle(r.title().trim());
        b.setAuthor(r.author().trim());
        b.setIsbn(IsbnService.normalizeIsbn(r.isbn()));
        b.setCategory(blankToNull(r.category()));
        b.setPrice(r.price());
        b.setOrigPrice(r.origPrice());
        b.setCondition(r.condition().trim());
        b.setCourse(blankToNull(r.course()));
        b.setMajor(majors.validateMajor(r.major()));
        b.setSemester(r.semester());
        b.setTradePlace(blankToNull(r.tradePlace()));
        b.setDescription(blankToNull(r.description()));
        b.setEdition(r.edition().trim());
        b.setDefect(r.defect().trim());
        b.setImageUrl1(urls.get(0));
        b.setImageUrl2(urls.size() > 1 ? urls.get(1) : null);
    }

    private static String blankToNull(String s) {
        return (s == null || s.isBlank()) ? null : s.trim();
    }

    /** 图片 URL 校验：最多 2 张、必须是 http(s) 公网地址（防把本地路径/base64 塞进库）。 */
    static List<String> validateImageUrls(List<String> urls) {
        if (urls == null || urls.isEmpty()) return List.of();
        List<String> cleaned = urls.stream()
                .filter(u -> u != null && !u.isBlank()).map(String::trim).toList();
        if (cleaned.size() > 2) throw new IllegalArgumentException("最多上传 2 张图片");
        for (String u : cleaned) {
            if (u.length() > 1000 || !(u.startsWith("https://") || u.startsWith("http://"))) {
                throw new IllegalArgumentException("图片地址不正确，请重新上传");
            }
        }
        return cleaned;
    }
}
