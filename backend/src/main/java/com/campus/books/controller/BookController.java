package com.campus.books.controller;

import com.campus.books.dto.Dtos.BookRequest;
import com.campus.books.dto.Dtos.BookView;
import com.campus.books.dto.Dtos.IsbnView;
import com.campus.books.security.AuthInterceptor;
import com.campus.books.service.BookService;
import com.campus.books.service.IsbnService;
import com.campus.books.service.ValuationService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;

@RestController
@RequestMapping("/api/books")
public class BookController {
    private final BookService bookService;
    private final ValuationService valuationService;
    private final IsbnService isbnService;

    public BookController(BookService b, ValuationService v, IsbnService isbn) {
        this.bookService = b; this.valuationService = v; this.isbnService = isbn;
    }

    /** 在售列表：分类/关键词/价格区间筛选（公开） */
    @GetMapping
    public List<BookView> list(@RequestParam(required = false) String category,
                               @RequestParam(required = false) String keyword,
                               @RequestParam(required = false) BigDecimal minPrice,
                               @RequestParam(required = false) BigDecimal maxPrice) {
        return bookService.search(category, keyword, minPrice, maxPrice)
                .stream().map(BookView::of).toList();
    }

    @GetMapping("/{id}")
    public BookView detail(@PathVariable Long id) {
        return BookView.of(bookService.detail(id));
    }

    /** 同 ISBN 比价：其他在售同版书按价格升序，无 ISBN 返回空列表（公开） */
    @GetMapping("/{id}/compare")
    public List<BookView> compare(@PathVariable Long id) {
        return bookService.compare(id).stream().map(BookView::of).toList();
    }

    /**
     * ISBN 查书信息自动填表（公开）：OpenLibrary/Google Books/本地教材库。
     * 路径 /isbn/{isbn} 是两段，与 /{id} 单段不冲突，Spring 按字面段优先匹配。
     */
    @GetMapping("/isbn/{isbn}")
    public IsbnView isbn(@PathVariable String isbn) {
        return isbnService.lookup(isbn);
    }

    /** 课表匹配（公开） */
    @GetMapping("/timetable")
    public List<BookView> timetable(@RequestParam String major,
                                    @RequestParam Integer semester) {
        return bookService.matchTimetable(major, semester)
                .stream().map(BookView::of).toList();
    }

    /** 自动估价（公开） */
    @GetMapping("/valuation")
    public ValuationService.Valuation valuation(@RequestParam BigDecimal origPrice,
                                                @RequestParam String condition,
                                                @RequestParam int years) {
        return valuationService.estimate(origPrice, condition, years);
    }

    /** 我的发布（需登录） */
    @GetMapping("/mine")
    public List<BookView> mine(HttpServletRequest req) {
        return bookService.mine(AuthInterceptor.currentUserId(req))
                .stream().map(BookView::of).toList();
    }

    @PostMapping
    public BookView publish(HttpServletRequest req,
                            @Valid @RequestBody BookRequest body) {
        return BookView.of(bookService.publish(AuthInterceptor.currentUserId(req), body));
    }

    @PutMapping("/{id}")
    public BookView update(HttpServletRequest req, @PathVariable Long id,
                           @Valid @RequestBody BookRequest body) {
        return BookView.of(bookService.update(AuthInterceptor.currentUserId(req), id, body));
    }

    @PostMapping("/{id}/offline")
    public BookView offline(HttpServletRequest req, @PathVariable Long id) {
        return BookView.of(bookService.setOffline(AuthInterceptor.currentUserId(req), id, true));
    }

    @PostMapping("/{id}/online")
    public BookView online(HttpServletRequest req, @PathVariable Long id) {
        return BookView.of(bookService.setOffline(AuthInterceptor.currentUserId(req), id, false));
    }
}
