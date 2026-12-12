package com.example.project.diary;

import java.time.Instant;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

/** ตาราง Diary_Update — โพสต์ไดอารี่ (รูป/วิดีโอ + คำบรรยาย) ของการจอง */
@Document(collection = "diary_updates")
public class DiaryUpdate {
    @Id
    private String id;          // diary_id
    @Indexed
    private String bookingId;   // FK → bookings (PLACEHOLDER)
    private String mediaUrl;    // /api/media/<ไฟล์> หรือ null ถ้าเป็นข้อความอย่างเดียว
    private String caption;
    private Instant createdAt;
    private Instant editedAt;   // null = ยังไม่เคยแก้ไขข้อความ

    public DiaryUpdate() {}

    public DiaryUpdate(String bookingId, String mediaUrl, String caption, Instant createdAt) {
        this.bookingId = bookingId;
        this.mediaUrl = mediaUrl;
        this.caption = caption;
        this.createdAt = createdAt;
    }

    public String getId() { return id; }
    public String getBookingId() { return bookingId; }
    public String getMediaUrl() { return mediaUrl; }
    public String getCaption() { return caption; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getEditedAt() { return editedAt; }

    /** ร้านแก้ข้อความบรรยาย (รูป/วิดีโอเดิมคงไว้) */
    public void editCaption(String caption, Instant at) {
        this.caption = caption;
        this.editedAt = at;
    }
}
