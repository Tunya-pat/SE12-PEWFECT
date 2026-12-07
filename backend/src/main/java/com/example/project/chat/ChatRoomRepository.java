package com.example.project.chat;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface ChatRoomRepository extends MongoRepository<ChatRoom, String> {
    Optional<ChatRoom> findByBookingId(String bookingId);
    List<ChatRoom> findByBookingIdIn(Collection<String> bookingIds);
    List<ChatRoom> findByStatusAndChatExpiresAtLessThanEqual(ChatRoomStatus status, Instant time);
}
