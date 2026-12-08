package com.example.project.chat;

import java.util.List;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class ChatController {
    private final ChatService service;

    public ChatController(ChatService service) { this.service = service; }

    /** กล่องแชทรวมของผู้ใช้ (PLACEHOLDER: เมื่อมี login ให้ใช้ผู้ใช้ที่เข้าสู่ระบบแทน userId) */
    @GetMapping("/chat-rooms")
    public List<ChatInboxItem> inbox(@RequestParam String userId) {
        return service.inbox(userId);
    }

    @GetMapping("/bookings/{bookingId}/chat-room")
    public ChatRoom room(@PathVariable String bookingId) {
        return service.roomForBooking(bookingId);
    }

    @GetMapping("/chat-rooms/{roomId}/messages")
    public List<ChatMessage> messages(@PathVariable String roomId, @RequestParam(required = false) String viewerId) {
        return service.listMessages(roomId, viewerId);
    }

    @PostMapping("/chat-rooms/{roomId}/messages")
    public ChatMessage send(@PathVariable String roomId, @Valid @RequestBody SendMessage request) {
        return service.send(roomId, request.senderId(), request.content());
    }

    // PLACEHOLDER: ตอนนี้ยังไม่มีระบบ login จึงรับ senderId จาก body เมื่อมี login ให้ดึงจากผู้ใช้ที่เข้าสู่ระบบแทน
    public record SendMessage(@NotBlank String senderId, @NotBlank @Size(max = 1000) String content) {}
}
