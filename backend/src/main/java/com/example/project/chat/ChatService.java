package com.example.project.chat;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
// PLACEHOLDER: เปลี่ยนเป็นคลาสจริงของทีม booking / user เมื่อรวมโค้ด
import com.example.project.placeholder.Booking;
import com.example.project.placeholder.BookingRepository;
import com.example.project.placeholder.User;
import com.example.project.placeholder.UserRepository;
import com.example.project.placeholder.UserRole;

/** U4 Send Chat Message และการปิดห้องอัตโนมัติ 1 วันหลังจบบริการ */
@Service
@EnableScheduling
public class ChatService {
    static final Duration GRACE_PERIOD = Duration.ofDays(1);
    /** กันสแปม: ส่งได้ไม่เกิน SPAM_LIMIT ข้อความภายใน SPAM_WINDOW ต่อผู้ส่ง */
    static final int SPAM_LIMIT = 5;
    static final Duration SPAM_WINDOW = Duration.ofSeconds(10);

    private final ChatRoomRepository rooms;
    private final ChatMessageRepository messages;
    private final BookingRepository bookings;
    private final UserRepository users;

    public ChatService(ChatRoomRepository rooms, ChatMessageRepository messages,
                       BookingRepository bookings, UserRepository users) {
        this.rooms = rooms;
        this.messages = messages;
        this.bookings = bookings;
        this.users = users;
    }

    /** เปิดห้องเมื่อเช็คอิน (ถ้ามีแล้วคืนห้องเดิม) */
    public ChatRoom openRoom(String bookingId) {
        return rooms.findByBookingId(bookingId).orElseGet(() -> rooms.save(new ChatRoom(bookingId, Instant.now())));
    }

    /** เมื่อบริการเสร็จสิ้น: ตั้งเวลาปิดห้อง = completed_at + 1 วัน */
    public void startGracePeriod(String bookingId) {
        rooms.findByBookingId(bookingId).ifPresent(room -> {
            room.startGracePeriod(Instant.now().plus(GRACE_PERIOD));
            rooms.save(room);
        });
    }

    public void postSystemMessage(String bookingId, MessageType type, String content, String mediaUrl) {
        rooms.findByBookingId(bookingId)
                .filter(room -> room.getStatus() != ChatRoomStatus.CLOSED)
                .ifPresent(room -> messages.save(new ChatMessage(room.getId(), null, SenderType.SYSTEM, type,
                        content, mediaUrl, Instant.now())));
    }

    public ChatRoom roomForBooking(String bookingId) {
        ChatRoom room = rooms.findByBookingId(bookingId).orElseThrow(() -> new ResponseStatusException(
                HttpStatus.NOT_FOUND, "ห้องแชทจะเปิดเมื่อพนักงานเช็คอินสัตว์เลี้ยงเข้ารับบริการ"));
        return closeIfExpired(room);
    }

    /** ดึงข้อความ และทำเครื่องหมายว่าอ่านแล้วสำหรับข้อความของคนอื่น */
    public List<ChatMessage> listMessages(String roomId, String viewerId) {
        requireRoom(roomId);
        List<ChatMessage> list = messages.findByRoomIdOrderByCreatedAtAsc(roomId);
        if (viewerId != null) {
            List<ChatMessage> unread = list.stream()
                    .filter(m -> !m.getIsRead() && !viewerId.equals(m.getSenderId()))
                    .toList();
            unread.forEach(ChatMessage::markRead);
            if (!unread.isEmpty()) messages.saveAll(unread);
        }
        return list;
    }

    public ChatMessage send(String roomId, String senderId, String content) {
        ChatRoom room = requireRoom(roomId);
        if (room.getStatus() == ChatRoomStatus.CLOSED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "ห้องแชทนี้ปิดแล้ว (เกิน 1 วันหลังจบบริการ)");
        }
        User sender = users.findById(senderId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "ไม่พบผู้ส่ง"));
        Booking booking = bookings.findById(room.getBookingId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "ไม่พบรายการจองนี้"));
        boolean allowed = sender.getRole() == UserRole.STAFF
                ? booking.getShopId().equals(sender.getShopId())
                : booking.getCustomerId().equals(sender.getId());
        if (!allowed) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "คุณไม่ได้อยู่ในรายการจองนี้");
        }

        Instant now = Instant.now();
        if (messages.countByRoomIdAndSenderIdAndCreatedAtAfter(roomId, senderId, now.minus(SPAM_WINDOW)) >= SPAM_LIMIT) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "คุณส่งข้อความเร็วเกินไป");
        }
        SenderType type = sender.getRole() == UserRole.STAFF ? SenderType.STAFF : SenderType.CUSTOMER;
        return messages.save(new ChatMessage(roomId, senderId, type, MessageType.TEXT, content.trim(), null, now));
    }

    /** ทุก 1 นาที: ปิดห้องที่เลยเวลาผ่อนผันและลบข้อความ */
    @Scheduled(fixedDelay = 60_000)
    public void closeExpiredRooms() {
        rooms.findByStatusAndChatExpiresAtLessThanEqual(ChatRoomStatus.GRACE_PERIOD, Instant.now())
                .forEach(this::closeIfExpired);
    }

    private ChatRoom requireRoom(String roomId) {
        ChatRoom room = rooms.findById(roomId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "ไม่พบห้องแชท"));
        return closeIfExpired(room);
    }

    private ChatRoom closeIfExpired(ChatRoom room) {
        if (room.isExpired(Instant.now())) {
            room.close();
            rooms.save(room);
            messages.deleteByRoomId(room.getId());
        }
        return room;
    }
}
