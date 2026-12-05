package com.example.project.diary;

import java.time.Instant;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import com.example.project.chat.ChatService;
import com.example.project.chat.MessageType;
import com.example.project.servicestatus.ServiceStatus;
import com.example.project.servicestatus.ServiceStatusService;

@Service
public class DiaryService {
    private final DiaryUpdateRepository diaries;
    private final MediaStorage storage;
    private final ServiceStatusService status;
    private final ChatService chat;

    public DiaryService(DiaryUpdateRepository diaries, MediaStorage storage, ServiceStatusService status, ChatService chat) {
        this.diaries = diaries;
        this.storage = storage;
        this.status = status;
        this.chat = chat;
    }

    /** U3 View Diary History (ใหม่สุดก่อน) */
    public List<DiaryUpdate> history(String bookingId) {
        status.requireBooking(bookingId);
        return diaries.findByBookingIdOrderByCreatedAtDesc(bookingId);
    }

    /** U2 Upload Diary Post: โพสต์ได้เฉพาะตอนสัตว์เลี้ยงอยู่ระหว่างให้บริการ/ฝากเลี้ยง */
    public DiaryUpdate post(String bookingId, MultipartFile file, String caption) {
        status.requireBooking(bookingId);
        ServiceStatus current = status.currentStatus(bookingId).orElse(null);
        if (current == null || current == ServiceStatus.COMPLETED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "โพสต์ไดอารี่ได้เฉพาะระหว่างที่สัตว์เลี้ยงอยู่ในขั้นตอนการให้บริการหรือฝากเลี้ยง");
        }
        String text = caption == null ? "" : caption.trim();
        boolean hasFile = file != null && !file.isEmpty();
        if (!hasFile && text.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "กรุณาแนบรูป/วิดีโอ หรือพิมพ์ข้อความบรรยาย");
        }
        if (text.length() > 2000) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "ข้อความบรรยายยาวเกิน 2000 ตัวอักษร");
        }
        String mediaUrl = hasFile ? storage.save(file) : null;
        DiaryUpdate saved = diaries.save(new DiaryUpdate(bookingId, mediaUrl, text, Instant.now()));

        // แจ้งเตือนลูกค้าในห้องแชทว่ามีไดอารี่ใหม่
        MessageType type = mediaUrl == null ? MessageType.TEXT
                : MediaStorage.isVideo(mediaUrl) ? MessageType.VIDEO : MessageType.IMAGE;
        chat.postSystemMessage(bookingId, type, "📔 มีไดอารี่ใหม่: " + (text.isEmpty() ? "(ไม่มีคำบรรยาย)" : text), mediaUrl);
        return saved;
    }
}
