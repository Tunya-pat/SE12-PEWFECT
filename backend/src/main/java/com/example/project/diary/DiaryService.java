package com.example.project.diary;

import java.time.Instant;
import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import com.example.project.chat.ChatLiveEvents;
import com.example.project.chat.ChatService;
import com.example.project.chat.MessageType;
import com.example.project.servicestatus.ServiceStatus;
import com.example.project.servicestatus.ServiceStatusService;
import com.example.project.booking.Booking;
// PLACEHOLDER: เปลี่ยนเป็นคลาสจริงของทีม user เมื่อรวมโค้ด
import com.example.project.placeholder.DemoUserRepository;
import com.example.project.placeholder.User;
import com.example.project.placeholder.UserRole;

@Service
public class DiaryService {
    private final DiaryUpdateRepository diaries;
    private final MediaStorage storage;
    private final ServiceStatusService status;
    private final ChatService chat;
    private ChatLiveEvents live;      // ไม่มีในเทส
    private DemoUserRepository users; // ไม่มีในเทส

    public DiaryService(DiaryUpdateRepository diaries, MediaStorage storage, ServiceStatusService status, ChatService chat) {
        this.diaries = diaries;
        this.storage = storage;
        this.status = status;
        this.chat = chat;
    }

    @Autowired(required = false)
    void setLive(ChatLiveEvents live) { this.live = live; }

    @Autowired(required = false)
    void setUsers(DemoUserRepository users) { this.users = users; }

    /** ร้านแก้ข้อความบรรยายของโพสต์ (รูป/วิดีโอเดิมคงไว้) */
    public DiaryUpdate editCaption(String bookingId, String diaryId, String staffId, String caption) {
        DiaryUpdate entry = requireEntryForStaff(bookingId, diaryId, staffId);
        String text = caption == null ? "" : caption.trim();
        if (text.isEmpty() && entry.getMediaUrl() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "โพสต์ที่ไม่มีรูป/วิดีโอต้องมีข้อความบรรยาย");
        }
        if (text.length() > 2000) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "ข้อความบรรยายยาวเกิน 2000 ตัวอักษร");
        }
        entry.editCaption(text, Instant.now());
        DiaryUpdate saved = diaries.save(entry);
        if (live != null) live.bookingChanged(bookingId);
        return saved;
    }

    /** ร้านลบโพสต์ที่ลงผิด: ลบไฟล์รูป/วิดีโอ และเอารูปนั้นออกจากข้อความแจ้งเตือนในห้องแชทด้วย */
    public void delete(String bookingId, String diaryId, String staffId) {
        DiaryUpdate entry = requireEntryForStaff(bookingId, diaryId, staffId);
        diaries.delete(entry);
        if (entry.getMediaUrl() != null) {
            chat.retractSystemMedia(bookingId, entry.getMediaUrl(), "(ร้านลบโพสต์ไดอารี่นี้แล้ว)");
            storage.delete(entry.getMediaUrl());
        }
        if (live != null) live.bookingChanged(bookingId);
    }

    /** โพสต์ต้องเป็นของการจองนี้ และผู้แก้ต้องเป็นพนักงานของร้านที่รับการจอง */
    private DiaryUpdate requireEntryForStaff(String bookingId, String diaryId, String staffId) {
        Booking booking = status.requireBooking(bookingId);
        User staff = staffId == null || users == null ? null : users.findById(staffId).orElse(null);
        if (staff == null || staff.getRole() != UserRole.STAFF || !booking.getShopId().equals(staff.getShopId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "แก้ไข/ลบไดอารี่ได้เฉพาะพนักงานของร้านนี้");
        }
        DiaryUpdate entry = diaries.findById(diaryId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "ไม่พบโพสต์ไดอารี่นี้"));
        if (!bookingId.equals(entry.getBookingId())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "ไม่พบโพสต์ไดอารี่นี้");
        }
        return entry;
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
        chat.postSystemMessage(bookingId, type, "มีไดอารี่ใหม่: " + (text.isEmpty() ? "(ไม่มีคำบรรยาย)" : text), mediaUrl);
        if (live != null) live.bookingChanged(bookingId); // ไทม์ไลน์ฝั่งลูกค้าที่เปิดอยู่ขึ้นโพสต์ใหม่ทันที
        return saved;
    }
}
