package com.campus.books.controller;

import com.campus.books.dto.Dtos.MeetingRequest;
import com.campus.books.dto.Dtos.OrderRequest;
import com.campus.books.dto.Dtos.OrderView;
import com.campus.books.security.AuthInterceptor;
import com.campus.books.service.OrderService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 下单面交（v6）：下单锁定进待协商 -> 聊天协商 -> 填地点时间进待面交
 * -> 买家确认收货完成。卖家不能单方面完成（403）。全部需登录。
 */
@RestController
@RequestMapping("/api/orders")
public class OrderController {
    private final OrderService orders;

    public OrderController(OrderService orders) { this.orders = orders; }

    @PostMapping
    public OrderView create(HttpServletRequest req,
                            @Valid @RequestBody OrderRequest body) {
        return orders.create(AuthInterceptor.currentUserId(req), body);
    }

    @GetMapping("/mine/buys")
    public List<OrderView> myBuys(HttpServletRequest req) {
        return orders.myBuys(AuthInterceptor.currentUserId(req));
    }

    @GetMapping("/mine/sells")
    public List<OrderView> mySells(HttpServletRequest req) {
        return orders.mySells(AuthInterceptor.currentUserId(req));
    }

    /** 协商一致后填/改面交地点时间，订单进入待面交。 */
    @PutMapping("/{id}/meeting")
    public OrderView meeting(HttpServletRequest req, @PathVariable Long id,
                             @Valid @RequestBody MeetingRequest body) {
        return orders.setMeeting(AuthInterceptor.currentUserId(req), id, body);
    }

    /** 买家面交后确认收货，完成交易。卖家调用返回 403。 */
    @PostMapping("/{id}/confirm-receipt")
    public OrderView confirmReceipt(HttpServletRequest req, @PathVariable Long id) {
        return orders.confirmReceipt(AuthInterceptor.currentUserId(req), id);
    }

    /** 旧版完成接口保留为别名，同样走买家确认收货校验（卖家 403）。 */
    @PostMapping("/{id}/done")
    public OrderView done(HttpServletRequest req, @PathVariable Long id) {
        return orders.confirmReceipt(AuthInterceptor.currentUserId(req), id);
    }

    /** 提醒对方协商/面交确认收货（发聊天消息）。 */
    @PostMapping("/{id}/remind")
    public OrderView remind(HttpServletRequest req, @PathVariable Long id) {
        return orders.remind(AuthInterceptor.currentUserId(req), id);
    }

    @PostMapping("/{id}/cancel")
    public OrderView cancel(HttpServletRequest req, @PathVariable Long id) {
        return orders.cancel(AuthInterceptor.currentUserId(req), id);
    }
}
