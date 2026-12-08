package com.example.project.chat;

import java.time.Instant;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

/** ตาราง Chat_Room — 1 ห้องต่อ 1 การจอง เปิดเมื่อเช็คอิน */
@Document(collection = "chat_rooms")
public class ChatRoom {
    @Id
    private String id;               // room_id
    @Indexed(unique = true)
    private String bookingId;        // FK → bookings (PLACEHOLDER)
    private ChatRoomStatus status;
    private Instant createdAt;
    private Instant chatExpiresAt;   // completed_at + 1 วัน (null ระหว่างให้บริการ)

    public ChatRoom() {}

    public ChatRoom(String bookingId, Instant createdAt) {
        this.bookingId = bookingId;
        this.status = ChatRoomStatus.ACTIVE;
        this.createdAt = createdAt;
    }

    public String getId() { return id; }
    public String getBookingId() { return bookingId; }
    public ChatRoomStatus getStatus() { return status; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getChatExpiresAt() { return chatExpiresAt; }

    void startGracePeriod(Instant expiresAt) {
        this.status = ChatRoomStatus.GRACE_PERIOD;
        this.chatExpiresAt = expiresAt;
    }

    void close() { this.status = ChatRoomStatus.CLOSED; }

    boolean isExpired(Instant now) {
        return status == ChatRoomStatus.GRACE_PERIOD && chatExpiresAt != null && !now.isBefore(chatExpiresAt);
    }
}
