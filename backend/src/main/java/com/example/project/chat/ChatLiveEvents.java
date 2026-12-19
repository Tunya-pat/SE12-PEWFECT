package com.example.project.chat;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import com.example.project.booking.Booking;
import com.example.project.booking.BookingRepository;
import com.example.project.placeholder.DemoUserRepository;
import com.example.project.placeholder.User;
import com.example.project.placeholder.UserRole;

/**
 * แชทแบบเรียลไทม์ด้วย Server-Sent Events (มีใน Spring อยู่แล้ว ไม่ต้องเพิ่ม dependency)
 * หน้าเว็บเปิดการเชื่อมต่อค้างไว้ 1 เส้นต่อผู้ใช้ เมื่อห้องไหนมีข้อความใหม่/ถูกอ่าน ระบบส่งแค่ roomId ไปบอก
 * แล้วหน้าเว็บค่อยดึงข้อความผ่าน API เดิม (ข้อมูลจริงยังผ่านการตรวจสิทธิ์ชุดเดิมทั้งหมด)
 */
@Component
public class ChatLiveEvents {
    /** key = "user:<id>" (ลูกค้า) หรือ "shop:<shopId>" (พนักงานทุกคนของร้าน) */
    private final Map<String, Set<SseEmitter>> listeners = new ConcurrentHashMap<>();
    private final ChatRoomRepository rooms;
    private final BookingRepository bookings;
    private final DemoUserRepository users;

    public ChatLiveEvents(ChatRoomRepository rooms, BookingRepository bookings, DemoUserRepository users) {
        this.rooms = rooms;
        this.bookings = bookings;
        this.users = users;
    }

    public SseEmitter subscribe(String userId) {
        User user = users.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "ไม่พบผู้ใช้"));
        String key = user.getRole() == UserRole.STAFF ? "shop:" + user.getShopId() : "user:" + user.getId();
        SseEmitter emitter = new SseEmitter(0L); // ไม่หมดเวลา (เบราว์เซอร์ต่อใหม่เองถ้าหลุด)
        Set<SseEmitter> set = listeners.computeIfAbsent(key, k -> ConcurrentHashMap.newKeySet());
        set.add(emitter);
        Runnable remove = () -> set.remove(emitter);
        emitter.onCompletion(remove);
        emitter.onTimeout(remove);
        emitter.onError(e -> remove.run());
        send(emitter, set, SseEmitter.event().name("ready").data("ok"));
        return emitter;
    }

    /** แจ้งทั้งสองฝ่ายของห้อง (ลูกค้าเจ้าของการจอง + พนักงานร้าน) ว่าห้องนี้มีความเปลี่ยนแปลง */
    public void roomChanged(String roomId) {
        rooms.findById(roomId).flatMap(room -> bookings.findById(room.getBookingId())).ifPresent(booking ->
                keysOf(booking).forEach(key -> broadcast(key, SseEmitter.event().name("room").data(roomId))));
    }

    /**
     * สถานะบริการหรือไดอารี่ของการจองนี้เปลี่ยน: แจ้งลูกค้าเจ้าของการจอง + พนักงานร้าน
     * หน้าติดตามสถานะที่เปิดค้างอยู่จะดึงสถานะ/ไดอารี่ล่าสุดเอง ไม่ต้องกดรีเฟรช
     */
    public void bookingChanged(String bookingId) {
        bookings.findById(bookingId).ifPresent(booking ->
                keysOf(booking).forEach(key -> broadcast(key, SseEmitter.event().name("booking").data(bookingId))));
    }

    /** ส่งสัญญาณกันการเชื่อมต่อถูกตัดเพราะเงียบนาน และเก็บกวาดการเชื่อมต่อที่ปิดไปแล้ว */
    @Scheduled(fixedRate = 25_000)
    public void heartbeat() {
        listeners.keySet().forEach(key -> broadcast(key, SseEmitter.event().comment("ping")));
    }

    private static List<String> keysOf(Booking booking) {
        return List.of("user:" + booking.getCustomerId(), "shop:" + booking.getShopId());
    }

    private void broadcast(String key, SseEmitter.SseEventBuilder event) {
        Set<SseEmitter> set = listeners.get(key);
        if (set == null) return;
        set.forEach(emitter -> send(emitter, set, event));
    }

    private static void send(SseEmitter emitter, Set<SseEmitter> set, SseEmitter.SseEventBuilder event) {
        try {
            emitter.send(event);
        } catch (IOException | IllegalStateException e) {
            set.remove(emitter);
        }
    }
}
