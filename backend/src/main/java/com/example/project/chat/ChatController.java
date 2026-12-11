package com.example.project.chat;

import java.util.List;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import com.example.project.diary.MediaStorage;

@RestController
@RequestMapping("/api")
public class ChatController {
    private final ChatService service;
    private final ChatLiveEvents live;
    private final MediaStorage storage;

    public ChatController(ChatService service, ChatLiveEvents live, MediaStorage storage) {
        this.service = service;
        this.live = live;
        this.storage = storage;
    }

    /** การเชื่อมต่อเรียลไทม์ (Server-Sent Events): ส่ง roomId มาบอกเมื่อห้องของผู้ใช้มีข้อความใหม่หรือถูกอ่าน */
    @GetMapping(value = "/chat-events", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter events(@RequestParam String userId) {
        return live.subscribe(userId);
    }

    /** ส่งรูป (JPG/PNG) หรือวิดีโอ (MP4) ในแชท: multipart/form-data = file + senderId + caption (ไม่บังคับ) */
    @PostMapping(value = "/chat-rooms/{roomId}/media", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ChatMessage sendMedia(@PathVariable String roomId, @RequestParam String senderId,
                                 @RequestParam MultipartFile file, @RequestParam(required = false) String caption) {
        service.roomOf(roomId, senderId); // ตรวจห้องและสิทธิ์ก่อนบันทึกไฟล์ลงเครื่อง
        return service.sendMedia(roomId, senderId, storage.save(file), caption);
    }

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
