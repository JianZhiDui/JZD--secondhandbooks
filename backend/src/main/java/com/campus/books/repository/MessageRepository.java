package com.campus.books.repository;

import com.campus.books.entity.Message;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;

public interface MessageRepository extends JpaRepository<Message, Long> {
    /** 两人之间的全部消息，按时间正序 */
    @Query("select m from Message m where (m.sender.id=:a and m.receiver.id=:b) " +
           "or (m.sender.id=:b and m.receiver.id=:a) order by m.id asc")
    List<Message> findConversation(@Param("a") Long a, @Param("b") Long b);

    /** 与我有关的消息（拼会话列表用） */
    @Query("select m from Message m where m.sender.id=:me or m.receiver.id=:me order by m.id desc")
    List<Message> findMine(@Param("me") Long me);

    long countByReceiverIdAndReadFalse(Long receiverId);

    /** 管理员删除用户时清理其聊天记录（订单/评价保留审计，聊天不保留） */
    @org.springframework.data.jpa.repository.Modifying
    @Query("delete from Message m where m.sender.id=:uid or m.receiver.id=:uid")
    void deleteByPartyId(@Param("uid") Long uid);
}
