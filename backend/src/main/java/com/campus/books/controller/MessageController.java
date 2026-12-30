package com.campus.books.controller;

import com.campus.books.dto.Dtos.ConversationView;
import com.campus.books.dto.Dtos.MessageRequest;
import com.campus.books.dto.Dtos.MessageView;
import com.campus.books.security.AuthInterceptor;
import com.campus.books.service.MessageService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/** 站内聊天：发送/会话列表/聊天记录/未读数，全部需登录。 */
@RestController
@RequestMapping("/api/messages")
public class MessageController {
    private final MessageService messages;

    public MessageController(MessageService messages) { this.messages = messages; }

    @PostMapping
    public MessageView send(HttpServletRequest req,
                            @Valid @RequestBody MessageRequest body) {
        return messages.send(AuthInterceptor.currentUserId(req), body);
    }

    @GetMapping("/conversations")
    public List<ConversationView> conversations(HttpServletRequest req) {
        return messages.conversations(AuthInterceptor.currentUserId(req));
    }

    @GetMapping("/with/{peerId}")
    public List<MessageView> with(HttpServletRequest req, @PathVariable Long peerId) {
        return messages.conversation(AuthInterceptor.currentUserId(req), peerId);
    }

    @GetMapping("/unread-count")
    public Map<String, Long> unread(HttpServletRequest req) {
        return Map.of("count", messages.unreadCount(AuthInterceptor.currentUserId(req)));
    }
}
