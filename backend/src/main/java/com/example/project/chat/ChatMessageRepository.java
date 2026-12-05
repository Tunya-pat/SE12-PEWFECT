package com.example.project.chat;

import java.time.Instant;
import java.util.List;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface ChatMessageRepository extends MongoRepository<ChatMessage, String> {
    List<ChatMessage> findByRoomIdOrderByCreatedAtAsc(String roomId);
    long countByRoomIdAndSenderIdAndCreatedAtAfter(String roomId, String senderId, Instant after);
    void deleteByRoomId(String roomId);
}
