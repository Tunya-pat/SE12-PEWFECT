package com.example.project.chat;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface ChatMessageRepository extends MongoRepository<ChatMessage, String> {
    List<ChatMessage> findByRoomIdOrderByCreatedAtAsc(String roomId);
    long countByRoomIdAndSenderIdAndCreatedAtAfter(String roomId, String senderId, Instant after);
    void deleteByRoomId(String roomId);
    List<ChatMessage> findByRoomIdAndMediaUrl(String roomId, String mediaUrl);
    Optional<ChatMessage> findFirstByRoomIdOrderByCreatedAtDesc(String roomId);
    /** ข้อความที่ผู้ใช้คนนี้ยังไม่ได้อ่าน (ไม่นับข้อความที่ตัวเองส่ง) */
    long countByRoomIdAndIsReadFalseAndSenderIdNot(String roomId, String userId);
}
