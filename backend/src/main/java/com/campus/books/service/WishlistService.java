package com.campus.books.service;

import com.campus.books.dto.Dtos.WishlistRequest;
import com.campus.books.dto.Dtos.WishlistView;
import com.campus.books.entity.Book;
import com.campus.books.entity.Message;
import com.campus.books.entity.User;
import com.campus.books.entity.Wishlist;
import com.campus.books.repository.BookRepository;
import com.campus.books.repository.MessageRepository;
import com.campus.books.repository.WishlistRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * 愿望单/求购（v7）：isbn/title/keyword 至少一项。
 * 新书发布成功后，匹配（ISBN 相同，或书名与愿望书名互为包含，
 * 或书名包含关键词）的愿望用户收到站内消息，卖家本人除外，
 * 同一用户多条愿望命中也只发一条。
 */
@Service
public class WishlistService {
    private final WishlistRepository wishlists;
    private final BookRepository books;
    private final MessageRepository messages;
    private final AuthService auth;

    public WishlistService(WishlistRepository wishlists, BookRepository books,
                           MessageRepository messages, AuthService auth) {
        this.wishlists = wishlists; this.books = books;
        this.messages = messages; this.auth = auth;
    }

    public List<WishlistView> mine(Long userId) {
        auth.requireUser(userId);
        return wishlists.findByUserIdOrderByIdDesc(userId).stream()
                .map(this::view).toList();
    }

    @Transactional
    public WishlistView create(Long userId, WishlistRequest req) {
        User user = auth.requireUser(userId);
        String isbn = IsbnService.normalizeIsbn(req.isbn());
        String title = blankToNull(req.title());
        String keyword = blankToNull(req.keyword());
        if (isbn == null && title == null && keyword == null) {
            throw new IllegalArgumentException("ISBN、书名、关键词至少填一项");
        }
        // 完全相同的愿望重复提交：直接返回已有那条，不重复建
        for (Wishlist w : wishlists.findByUserIdOrderByIdDesc(userId)) {
            if (Objects.equals(w.getIsbn(), isbn)
                    && Objects.equals(w.getTitle(), title)
                    && Objects.equals(w.getKeyword(), keyword)) {
                return view(w);
            }
        }
        Wishlist w = new Wishlist();
        w.setUser(user);
        w.setIsbn(isbn);
        w.setTitle(title);
        w.setKeyword(keyword);
        return view(wishlists.save(w));
    }

    @Transactional
    public void delete(Long userId, Long wishlistId) {
        auth.requireUser(userId);
        Wishlist w = wishlists.findById(wishlistId)
                .filter(x -> x.getUser().getId().equals(userId))
                .orElseThrow(() -> new IllegalArgumentException("愿望单不存在"));
        wishlists.delete(w);
    }

    /**
     * 发布成功后调用（在发布事务内）：给匹配的愿望用户发站内消息。
     * 已禁用/删除的用户不发；同一用户只发一条。
     */
    @Transactional
    public void notifyMatches(Book book) {
        Set<Long> notified = new HashSet<>();
        for (Wishlist w : wishlists.findByUserIdNot(book.getSeller().getId())) {
            User target = w.getUser();
            if (!target.isActive() || notified.contains(target.getId())) continue;
            if (!matches(w, book)) continue;
            Message m = new Message();
            m.setSender(book.getSeller());
            m.setReceiver(target);
            m.setBookId(book.getId());
            m.setContent("你愿望单里的《" + book.getTitle() + "》有人发布了，售价 "
                    + book.getPrice().stripTrailingZeros().toPlainString()
                    + " 元，快去看看吧，手慢无！");
            messages.save(m);
            notified.add(target.getId());
        }
    }

    /** 匹配规则与 BookRepository.countWishlistMatches 的 SQL 保持一致。 */
    static boolean matches(Wishlist w, Book book) {
        if (w.getIsbn() != null && w.getIsbn().equals(book.getIsbn())) return true;
        String bookTitle = book.getTitle() == null ? "" : book.getTitle().toLowerCase();
        if (w.getTitle() != null) {
            String t = w.getTitle().toLowerCase();
            if (bookTitle.contains(t) || t.contains(bookTitle)) return true;
        }
        return w.getKeyword() != null
                && bookTitle.contains(w.getKeyword().toLowerCase());
    }

    private WishlistView view(Wishlist w) {
        long matched = books.countWishlistMatches(w.getIsbn(), w.getTitle(), w.getKeyword());
        return WishlistView.of(w, matched);
    }

    private static String blankToNull(String s) {
        return (s == null || s.isBlank()) ? null : s.trim();
    }
}
