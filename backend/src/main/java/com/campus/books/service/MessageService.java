package com.campus.books.service;

import com.campus.books.dto.Dtos.ConversationView;
import com.campus.books.dto.Dtos.MessageRequest;
import com.campus.books.dto.Dtos.MessageView;
import com.campus.books.entity.Message;
import com.campus.books.entity.User;
import com.campus.books.repository.MessageRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class MessageService {
    /** 防诈骗关键词：命中只在消息上带 warning 提醒，不拦截发送。 */
    private static final String[] FRAUD_KEYWORDS = {
            "微信", "wechat", "vx", "v信", "qq", "支付宝",
            "转账", "汇款", "定金", "押金", "先付款", "先付钱", "提前付款",
            "扫码付款", "付款码", "收款码", "银行卡", "私下交易", "加我好友"
    };

    static final String FRAUD_WARNING =
            "防诈骗提醒：消息涉及站外联系或提前付款时请提高警惕，"
            + "坚持当面验书、当面付款，不要提前转账或交定金。";

    /** 检测防诈骗关键词：命中返回警告文案，否则 null。 */
    static String detectWarning(String content) {
        if (content == null) return null;
        String lower = content.toLowerCase();
        for (String kw : FRAUD_KEYWORDS) {
            if (lower.contains(kw)) return FRAUD_WARNING;
        }
        return null;
    }

    private final MessageRepository repo;
    private final AuthService auth;

    public MessageService(MessageRepository repo, AuthService auth) {
        this.repo = repo; this.auth = auth;
    }

    @Transactional
    public MessageView send(Long senderId, MessageRequest req) {
        if (senderId.equals(req.receiverId())) {
            throw new IllegalArgumentException("不能给自己发消息");
        }
        User sender = auth.requireUser(senderId);
        User receiver = auth.requireUser(req.receiverId());
        Message m = new Message();
        m.setSender(sender);
        m.setReceiver(receiver);
        m.setBookId(req.bookId());
        m.setContent(req.content().trim());
        Message saved = repo.save(m);
        return MessageView.of(saved, detectWarning(saved.getContent()));
    }

    /** 与某人的聊天记录，打开即把对方发给我的标已读 */
    @Transactional
    public List<MessageView> conversation(Long me, Long peerId) {
        List<Message> list = repo.findConversation(me, peerId);
        boolean dirty = false;
        for (Message m : list) {
            if (m.getReceiver().getId().equals(me) && !Boolean.TRUE.equals(m.getRead())) {
                m.setRead(true);
                dirty = true;
            }
        }
        if (dirty) repo.saveAll(list);
        return list.stream()
                .map(m -> MessageView.of(m, detectWarning(m.getContent())))
                .toList();
    }

    /** 会话列表：按对方聚合，带最后一条和未读数 */
    public List<ConversationView> conversations(Long me) {
        Map<Long, ConversationView> map = new LinkedHashMap<>();
        Map<Long, Long> unread = new LinkedHashMap<>();
        for (Message m : repo.findMine(me)) { // 已按 id 倒序，第一条即最新
            User peer = m.getSender().getId().equals(me) ? m.getReceiver() : m.getSender();
            if (m.getReceiver().getId().equals(me) && !Boolean.TRUE.equals(m.getRead())) {
                unread.merge(peer.getId(), 1L, Long::sum);
            }
            map.putIfAbsent(peer.getId(), new ConversationView(
                    peer.getId(), peer.getNickname(), m.getContent(), m.getCreatedAt(), 0));
        }
        List<ConversationView> out = new ArrayList<>();
        map.forEach((peerId, v) -> out.add(new ConversationView(
                v.peerId(), v.peerNickname(), v.lastContent(), v.lastTime(),
                unread.getOrDefault(peerId, 0L))));
        return out;
    }

    public long unreadCount(Long me) {
        return repo.countByReceiverIdAndReadFalse(me);
    }
}
