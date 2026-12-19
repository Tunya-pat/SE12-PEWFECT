package com.example.project.chat;

import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
// PLACEHOLDER: เปลี่ยนเป็นคลาสจริงของทีม booking / user เมื่อรวมโค้ด
import com.example.project.booking.Booking;
import com.example.project.booking.BookingRepository;
import com.example.project.placeholder.PetProfile;
import com.example.project.placeholder.PetProfileRepository;
import com.example.project.placeholder.ServiceType;
import com.example.project.placeholder.Shop;
import com.example.project.placeholder.DemoShopRepository;
import com.example.project.placeholder.User;
import com.example.project.placeholder.DemoUserRepository;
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
    private final DemoUserRepository users;
    private final DemoShopRepository shops;
    private final PetProfileRepository pets;
    /** แจ้งหน้าเว็บแบบเรียลไทม์ (ไม่บังคับ: ในเทสไม่มีก็ทำงานได้) */
    private ChatLiveEvents live;

    public ChatService(ChatRoomRepository rooms, ChatMessageRepository messages, BookingRepository bookings,
                       DemoUserRepository users, DemoShopRepository shops, PetProfileRepository pets) {
        this.rooms = rooms;
        this.messages = messages;
        this.bookings = bookings;
        this.users = users;
        this.shops = shops;
        this.pets = pets;
    }

    @Autowired(required = false)
    void setLive(ChatLiveEvents live) { this.live = live; }

    private void notifyRoom(String roomId) {
        if (live != null) live.roomChanged(roomId);
    }

    /**
     * กล่องแชทรวม: ห้องแชททุกห้องของผู้ใช้ (ลูกค้า = ทุกการจองของตัวเอง, พนักงาน = ทุกการจองของร้าน)
     * เรียงจากห้องที่มีข้อความล่าสุดก่อน พร้อมข้อความล่าสุดและจำนวนที่ยังไม่อ่าน
     */
    public List<ChatInboxItem> inbox(String userId) {
        User user = users.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "ไม่พบผู้ใช้"));
        boolean staff = user.getRole() == UserRole.STAFF;
        List<Booking> list = staff ? bookings.findByShopId(user.getShopId()) : bookings.findByUserId(user.getId());
        Map<String, Booking> byId = list.stream().collect(Collectors.toMap(Booking::getId, Function.identity()));
        if (byId.isEmpty()) return List.of();

        return rooms.findByBookingIdIn(byId.keySet()).stream()
                .map(this::closeIfExpired)
                .map(room -> toInboxItem(room, byId.get(room.getBookingId()), userId, staff))
                .sorted(Comparator.comparing(ChatInboxItem::sortTime, Comparator.nullsLast(Comparator.reverseOrder())))
                .toList();
    }

    private ChatInboxItem toInboxItem(ChatRoom room, Booking booking, String userId, boolean staff) {
        ChatMessage last = messages.findFirstByRoomIdOrderByCreatedAtDesc(room.getId()).orElse(null);
        String petName = pets.findById(booking.getPetId()).map(PetProfile::getName).orElse("-");
        // ลูกค้าเห็นชื่อร้าน พนักงานเห็นชื่อลูกค้า
        String title = staff
                ? users.findById(booking.getCustomerId()).map(User::getName).orElse("ลูกค้า")
                : shops.findById(booking.getShopId()).map(Shop::getName).orElse("ร้าน");
        String service = booking.getServiceType() == ServiceType.BOARDING ? "ฝากเลี้ยง" : "อาบน้ำ ตัดขน";
        return new ChatInboxItem(
                room.getId(), room.getBookingId(), room.getStatus(), room.getChatExpiresAt(),
                title, petName + " · " + service,
                last == null ? null : previewOf(last),
                last == null ? null : last.getSenderType(),
                last != null && userId.equals(last.getSenderId()),
                last == null ? room.getCreatedAt() : last.getCreatedAt(),
                room.getStatus() == ChatRoomStatus.CLOSED ? 0
                        : messages.countByRoomIdAndIsReadFalseAndSenderIdNot(room.getId(), userId));
    }

    /** ข้อความล่าสุดในกล่องแชทรวม: รูป/วิดีโอที่ไม่มีคำบรรยายให้ขึ้นว่าส่งรูปหรือวิดีโอ */
    private static String previewOf(ChatMessage m) {
        if (m.getContent() != null && !m.getContent().isBlank()) return m.getContent();
        if (m.getMessageType() == MessageType.IMAGE) return "📷 ส่งรูปภาพ";
        if (m.getMessageType() == MessageType.VIDEO) return "🎬 ส่งวิดีโอ";
        return m.getContent();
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
                .ifPresent(room -> {
                    messages.save(new ChatMessage(room.getId(), null, SenderType.SYSTEM, type,
                            content, mediaUrl, Instant.now()));
                    notifyRoom(room.getId());
                });
    }

    /** ร้านลบโพสต์ไดอารี่: เอารูป/วิดีโอนั้นออกจากข้อความแจ้งเตือนในห้องแชทด้วย */
    public void retractSystemMedia(String bookingId, String mediaUrl, String note) {
        if (mediaUrl == null) return;
        rooms.findByBookingId(bookingId).ifPresent(room -> {
            List<ChatMessage> found = messages.findByRoomIdAndMediaUrl(room.getId(), mediaUrl).stream()
                    .filter(m -> m.getSenderType() == SenderType.SYSTEM).toList();
            if (found.isEmpty()) return;
            found.forEach(m -> m.retractMedia(note));
            messages.saveAll(found);
            notifyRoom(room.getId());
        });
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
            if (!unread.isEmpty()) {
                messages.saveAll(unread);
                notifyRoom(roomId); // ให้ฝั่งผู้ส่งเห็น "อ่านแล้ว" ทันที
            }
        }
        return list;
    }

    public ChatMessage send(String roomId, String senderId, String content) {
        return save(roomId, senderId, MessageType.TEXT, content.trim(), null);
    }

    /** ส่งรูป/วิดีโอในแชท (ไฟล์ถูกบันทึกแล้ว รับเป็น URL) พร้อมคำบรรยายไม่บังคับ */
    public ChatMessage sendMedia(String roomId, String senderId, String mediaUrl, String caption) {
        String text = caption == null ? "" : caption.trim();
        if (text.length() > 1000) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "คำบรรยายยาวเกิน 1000 ตัวอักษร");
        }
        MessageType type = mediaUrl != null && mediaUrl.toLowerCase().endsWith(".mp4") ? MessageType.VIDEO : MessageType.IMAGE;
        return save(roomId, senderId, type, text, mediaUrl);
    }

    /** ตรวจว่าห้องยังเปิดและผู้ส่งอยู่ในการจองนี้ (ลูกค้าเจ้าของ หรือพนักงานของร้าน) คืนผู้ส่ง */
    public User roomOf(String roomId, String senderId) {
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
        return sender;
    }

    /** ตรวจห้อง/สิทธิ์ผู้ส่ง/กันสแปม แล้วบันทึกข้อความ */
    private ChatMessage save(String roomId, String senderId, MessageType messageType, String content, String mediaUrl) {
        User sender = roomOf(roomId, senderId);

        Instant now = Instant.now();
        if (messages.countByRoomIdAndSenderIdAndCreatedAtAfter(roomId, senderId, now.minus(SPAM_WINDOW)) >= SPAM_LIMIT) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "คุณส่งข้อความเร็วเกินไป");
        }
        SenderType type = sender.getRole() == UserRole.STAFF ? SenderType.STAFF : SenderType.CUSTOMER;
        ChatMessage saved = messages.save(new ChatMessage(roomId, senderId, type, messageType, content, mediaUrl, now));
        notifyRoom(roomId);
        return saved;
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
