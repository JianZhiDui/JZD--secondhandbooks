package com.campus.books.service;

import com.campus.books.dto.Dtos.MeetingRequest;
import com.campus.books.dto.Dtos.OrderRequest;
import com.campus.books.dto.Dtos.OrderView;
import com.campus.books.entity.Book;
import com.campus.books.entity.Message;
import com.campus.books.entity.Order;
import com.campus.books.entity.User;
import com.campus.books.repository.BookRepository;
import com.campus.books.repository.MessageRepository;
import com.campus.books.repository.OrderRepository;
import com.campus.books.repository.ReviewRepository;
import com.campus.books.security.ForbiddenException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 订单状态机（v6 面交流程）：
 * NEGOTIATING(待协商) --双方聊天协商、任一方填齐地点时间--> MEETING(待面交)
 * MEETING --买家面交后确认收货--> DONE(已完成，书籍 SOLD，之后才能评价)
 * NEGOTIATING/MEETING --任一方取消--> CANCELLED(书籍恢复在售)
 * 卖家不能单方面完成订单：确认收货仅买家可调，卖家/第三方调用返回 403。
 * 下单即把书籍置 RESERVED 锁定；下单同时自动给卖家发协商消息。
 *
 * v7 48 小时超时：未完成订单下单后 48 小时（createdAt+48h，不另加列）
 * 自动取消、书籍恢复在售、双方各收到一条系统提醒。
 * 三条触发路径共用同一取消逻辑且防重复（行锁 + 状态复查）：
 * 每小时定时任务、查询我的订单时懒取消、操作单个订单/下单前懒取消。
 */
@Service
public class OrderService {
    private static final Logger log = LoggerFactory.getLogger(OrderService.class);

    /** 未完成订单有效期（小时）。 */
    static final long EXPIRE_HOURS = 48;
    private static final List<String> OPEN_STATUSES = List.of("NEGOTIATING", "MEETING");

    private final OrderRepository orders;
    private final BookRepository books;
    private final ReviewRepository reviews;
    private final MessageRepository messages;
    private final AuthService auth;

    public OrderService(OrderRepository orders, BookRepository books,
                        ReviewRepository reviews, MessageRepository messages,
                        AuthService auth) {
        this.orders = orders; this.books = books; this.reviews = reviews;
        this.messages = messages; this.auth = auth;
    }

    static LocalDateTime expiresAt(Order o) {
        return o.getCreatedAt().plusHours(EXPIRE_HOURS);
    }

    static boolean isExpired(Order o, LocalDateTime now) {
        return OPEN_STATUSES.contains(o.getStatus()) && !expiresAt(o).isAfter(now);
    }

    @Transactional(noRollbackFor = IllegalArgumentException.class)
    public OrderView create(Long buyerId, OrderRequest req) {
        User buyer = auth.requireUser(buyerId);
        Book book = books.findById(req.bookId())
                .orElseThrow(() -> new IllegalArgumentException("书籍不存在"));
        if (book.getSeller().getId().equals(buyerId)) {
            throw new IllegalArgumentException("不能买自己发布的书");
        }
        // 这本书若被一笔已超时的订单锁着，先自动取消那笔再判断能否下单
        for (Order o : orders.findByBookIdOrderByIdDesc(book.getId())) {
            expireIfOverdue(o.getId());
        }
        if (!"ON_SALE".equals(book.getStatus())) {
            throw new IllegalArgumentException("这本书已被下单或已售出");
        }
        book.setStatus("RESERVED");
        books.save(book);

        Order o = new Order();
        o.setBook(book);
        o.setBuyer(buyer);
        o.setSeller(book.getSeller());
        o.setStatus("NEGOTIATING");
        o.setTradePlace(blankToNull(req.tradePlace()));
        o.setTradeTime(blankToNull(req.tradeTime()));
        Order saved = orders.save(o);

        StringBuilder sb = new StringBuilder("你好，我下单了《")
                .append(book.getTitle()).append("》（订单 #").append(saved.getId()).append("）。");
        if (saved.getTradePlace() != null || saved.getTradeTime() != null) {
            sb.append("我提议");
            if (saved.getTradeTime() != null) sb.append(" ").append(saved.getTradeTime());
            if (saved.getTradePlace() != null) sb.append(" 在 ").append(saved.getTradePlace());
            sb.append(" 面交");
        } else {
            sb.append("我们约个面交地点和时间吧");
        }
        sb.append("，可以吗？协商好后在订单里填地点时间。48 小时内未完成交易订单会自动取消哦。");
        notify(buyer, book.getSeller(), book.getId(), sb.toString());
        return view(saved, buyerId);
    }

    /** 查询时懒取消：先把我参与的过期未完成订单自动取消，再返回列表。 */
    @Transactional
    public List<OrderView> myBuys(Long userId) {
        List<Order> list = orders.findByBuyerIdOrderByIdDesc(userId);
        list.forEach(o -> expireIfOverdue(o.getId()));
        return list.stream().map(o -> view(o, userId)).toList();
    }

    @Transactional
    public List<OrderView> mySells(Long userId) {
        List<Order> list = orders.findBySellerIdOrderByIdDesc(userId);
        list.forEach(o -> expireIfOverdue(o.getId()));
        return list.stream().map(o -> view(o, userId)).toList();
    }

    /** 每小时扫一遍过期未完成订单并自动取消（与懒取消共用逻辑，防重复）。 */
    @Scheduled(fixedRate = 60 * 60 * 1000L, initialDelay = 60 * 1000L)
    @Transactional
    public void expireOverdueOrders() {
        LocalDateTime cutoff = LocalDateTime.now().minusHours(EXPIRE_HOURS);
        List<Order> overdue = orders.findByStatusInAndCreatedAtBefore(OPEN_STATUSES, cutoff);
        int cancelled = 0;
        for (Order o : overdue) {
            if (expireIfOverdue(o.getId())) cancelled++;
        }
        if (cancelled > 0) log.info("48 小时超时自动取消订单 {} 笔", cancelled);
    }

    /**
     * 若订单已超时未完成则自动取消：书籍恢复在售，双方各收一条系统提醒。
     * 行锁加载 + 状态复查，定时任务与懒取消并发也不会重复取消/重复通知。
     * 返回 true 表示本次执行了取消。调用方须在事务内。
     */
    boolean expireIfOverdue(Long orderId) {
        Order o = orders.findByIdForUpdate(orderId).orElse(null);
        if (o == null || !isExpired(o, LocalDateTime.now())) return false;
        Book b = o.getBook();
        o.setStatus("CANCELLED");
        orders.save(o);
        if ("RESERVED".equals(b.getStatus())) {
            b.setStatus("ON_SALE");
            books.save(b);
        }
        String text = "【系统提醒】订单 #" + o.getId() + "《" + b.getTitle()
                + "》超过 48 小时未完成，已自动取消，书籍恢复在售。";
        notify(o.getSeller(), o.getBuyer(), b.getId(), text);
        notify(o.getBuyer(), o.getSeller(), b.getId(), text);
        return true;
    }

    /**
     * 操作订单前先懒取消：已超时则明确报错，不让用户对着死订单操作。
     * 调用方方法标了 noRollbackFor=IllegalArgumentException，
     * 保证这里的自动取消落库、不被报错回滚。
     */
    private void expireOrThrow(Order o) {
        if (expireIfOverdue(o.getId())) {
            throw new IllegalArgumentException(
                    "订单超过 48 小时未完成，已自动取消，书籍恢复在售");
        }
    }

    /** 协商一致后填写/修改面交地点时间（买卖任一方），填齐进入待面交，并聊天通知对方。 */
    @Transactional(noRollbackFor = IllegalArgumentException.class)
    public OrderView setMeeting(Long userId, Long orderId, MeetingRequest req) {
        Order o = requireOrder(orderId);
        requireParty(o, userId);
        expireOrThrow(o);
        if (!"NEGOTIATING".equals(o.getStatus()) && !"MEETING".equals(o.getStatus())) {
            throw new IllegalArgumentException("订单已结束，不能再改面交安排");
        }
        o.setTradePlace(req.tradePlace().trim());
        o.setTradeTime(req.tradeTime().trim());
        o.setStatus("MEETING");
        Order saved = orders.save(o);
        notify(auth.requireUser(userId), peerOf(o, userId), o.getBook().getId(),
                "订单 #" + o.getId() + "《" + o.getBook().getTitle() + "》面交安排已定："
                        + o.getTradeTime() + " 在 " + o.getTradePlace()
                        + " 面交。面交后请买家在订单里点「确认收货」。");
        return view(saved, userId);
    }

    /** 确认收货（完成交易）：仅买家、仅待面交。卖家/第三方调用 403。 */
    @Transactional(noRollbackFor = IllegalArgumentException.class)
    public OrderView confirmReceipt(Long userId, Long orderId) {
        Order o = requireOrder(orderId);
        if (!o.getBuyer().getId().equals(userId)) {
            throw new ForbiddenException("只有买家面交后确认收货才能完成交易，卖家不能单方面完成");
        }
        expireOrThrow(o);
        if ("NEGOTIATING".equals(o.getStatus())) {
            throw new IllegalArgumentException("先和卖家协商好地点时间、填进订单，再面交确认收货");
        }
        if (!"MEETING".equals(o.getStatus())) {
            throw new IllegalArgumentException("订单状态不允许确认收货");
        }
        o.setStatus("DONE");
        Book b = o.getBook();
        b.setStatus("SOLD");
        books.save(b);
        Order saved = orders.save(o);
        notify(o.getBuyer(), o.getSeller(), b.getId(),
                "订单 #" + o.getId() + "《" + b.getTitle() + "》我已确认收货，交易完成，谢谢！");
        return view(saved, userId);
    }

    /** 提醒对方（卖家催协商/收货，或买家催带书），发一条聊天消息。 */
    @Transactional(noRollbackFor = IllegalArgumentException.class)
    public OrderView remind(Long userId, Long orderId) {
        Order o = requireOrder(orderId);
        requireParty(o, userId);
        expireOrThrow(o);
        if (!"NEGOTIATING".equals(o.getStatus()) && !"MEETING".equals(o.getStatus())) {
            throw new IllegalArgumentException("订单已结束，不用提醒了");
        }
        boolean iAmSeller = o.getSeller().getId().equals(userId);
        String text = "NEGOTIATING".equals(o.getStatus())
                ? "提醒一下：订单 #" + o.getId() + "《" + o.getBook().getTitle()
                  + "》还在待协商，我们约个面交地点和时间吧。"
                : (iAmSeller
                  ? "提醒一下：订单 #" + o.getId() + "《" + o.getBook().getTitle()
                    + "》约的是 " + o.getTradeTime() + " 在 " + o.getTradePlace()
                    + " 面交，面交后麻烦点「确认收货」哦。"
                  : "提醒一下：订单 #" + o.getId() + "《" + o.getBook().getTitle()
                    + "》约的是 " + o.getTradeTime() + " 在 " + o.getTradePlace() + " 面交，别忘了带书哦。");
        notify(auth.requireUser(userId), peerOf(o, userId), o.getBook().getId(), text);
        return view(o, userId);
    }

    /** 任一方取消未完成订单，书籍恢复在售，并聊天通知对方。已超时的按自动取消处理。 */
    @Transactional
    public OrderView cancel(Long userId, Long orderId) {
        Order o = requireOrder(orderId);
        requireParty(o, userId);
        if (expireIfOverdue(o.getId())) {
            return view(o, userId);
        }
        if ("DONE".equals(o.getStatus()) || "CANCELLED".equals(o.getStatus())) {
            throw new IllegalArgumentException("订单已结束，不能取消");
        }
        o.setStatus("CANCELLED");
        Book b = o.getBook();
        if ("RESERVED".equals(b.getStatus())) {
            b.setStatus("ON_SALE");
            books.save(b);
        }
        Order saved = orders.save(o);
        notify(auth.requireUser(userId), peerOf(o, userId), b.getId(),
                "订单 #" + o.getId() + "《" + b.getTitle() + "》已取消，书籍恢复在售。");
        return view(saved, userId);
    }

    Order requireOrder(Long id) {
        return orders.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("订单不存在"));
    }

    static void requireParty(Order o, Long userId) {
        if (!o.getBuyer().getId().equals(userId) && !o.getSeller().getId().equals(userId)) {
            throw new ForbiddenException("不是你的订单");
        }
    }

    private static User peerOf(Order o, Long userId) {
        return o.getBuyer().getId().equals(userId) ? o.getSeller() : o.getBuyer();
    }

    private void notify(User from, User to, Long bookId, String content) {
        Message m = new Message();
        m.setSender(from);
        m.setReceiver(to);
        m.setBookId(bookId);
        m.setContent(content);
        messages.save(m);
    }

    private static String blankToNull(String s) {
        return (s == null || s.isBlank()) ? null : s.trim();
    }

    private OrderView view(Order o, Long me) {
        return new OrderView(o.getId(), o.getBook().getId(), o.getBook().getTitle(),
                o.getBook().getPrice(), o.getBuyer().getId(), o.getBuyer().getNickname(),
                o.getSeller().getId(), o.getSeller().getNickname(), o.getStatus(),
                o.getTradePlace(), o.getTradeTime(),
                reviews.existsByOrderIdAndReviewerId(o.getId(), me), o.getCreatedAt(),
                expiresAt(o));
    }
}
