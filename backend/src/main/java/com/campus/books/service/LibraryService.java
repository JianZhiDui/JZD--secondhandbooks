package com.campus.books.service;

import com.campus.books.dto.Dtos.BookView;
import com.campus.books.dto.Dtos.FavoriteToggleView;
import com.campus.books.entity.Book;
import com.campus.books.entity.BrowseHistory;
import com.campus.books.entity.Favorite;
import com.campus.books.entity.User;
import com.campus.books.repository.BookRepository;
import com.campus.books.repository.BrowseHistoryRepository;
import com.campus.books.repository.FavoriteRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/** 收藏与浏览历史（v7），全部需登录；已删除书籍不出现在列表里。 */
@Service
public class LibraryService {
    private final FavoriteRepository favorites;
    private final BrowseHistoryRepository history;
    private final BookRepository books;
    private final AuthService auth;

    public LibraryService(FavoriteRepository favorites, BrowseHistoryRepository history,
                          BookRepository books, AuthService auth) {
        this.favorites = favorites; this.history = history;
        this.books = books; this.auth = auth;
    }

    /** 收藏/取消收藏切换：已收藏再点一次即取消。 */
    @Transactional
    public FavoriteToggleView toggleFavorite(Long userId, Long bookId) {
        User user = auth.requireUser(userId);
        Book book = requireBook(bookId);
        var existing = favorites.findByUserIdAndBookId(userId, bookId);
        if (existing.isPresent()) {
            favorites.delete(existing.get());
            return new FavoriteToggleView(false);
        }
        Favorite f = new Favorite();
        f.setUser(user);
        f.setBook(book);
        favorites.save(f);
        return new FavoriteToggleView(true);
    }

    /** 我的收藏：最近收藏在前，已删除书籍过滤掉。 */
    public List<BookView> myFavorites(Long userId) {
        auth.requireUser(userId);
        return favorites.findByUserIdOrderByIdDesc(userId).stream()
                .map(Favorite::getBook)
                .filter(b -> !"DELETED".equals(b.getStatus()))
                .map(BookView::of)
                .toList();
    }

    /** 记录一次浏览：同一本书只保留一条，刷新浏览时间。 */
    @Transactional
    public void recordHistory(Long userId, Long bookId) {
        User user = auth.requireUser(userId);
        Book book = requireBook(bookId);
        BrowseHistory h = history.findByUserIdAndBookId(userId, bookId)
                .orElseGet(() -> {
                    BrowseHistory n = new BrowseHistory();
                    n.setUser(user);
                    n.setBook(book);
                    return n;
                });
        h.setViewedAt(LocalDateTime.now());
        history.save(h);
    }

    /** 浏览历史：最近浏览在前，最多 50 条，已删除书籍过滤掉。 */
    public List<BookView> myHistory(Long userId) {
        auth.requireUser(userId);
        return history.findTop50ByUserIdOrderByViewedAtDescIdDesc(userId).stream()
                .map(BrowseHistory::getBook)
                .filter(b -> !"DELETED".equals(b.getStatus()))
                .map(BookView::of)
                .toList();
    }

    private Book requireBook(Long bookId) {
        Book b = books.findById(bookId)
                .orElseThrow(() -> new IllegalArgumentException("书籍不存在"));
        if ("DELETED".equals(b.getStatus())) {
            throw new IllegalArgumentException("书籍不存在");
        }
        return b;
    }
}
