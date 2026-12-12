package com.example.project.review;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

/** ตาราง Review — รีวิวและคะแนนร้านจากเจ้าของสัตว์เลี้ยง 1 การจองรีวิวได้ 1 ครั้ง */
@Document(collection = "reviews")
public class Review {
    @Id
    private String id;              // review_id
    @Indexed(unique = true)
    private String bookingId;       // FK → bookings (1 การจอง = 1 รีวิว)
    @Indexed
    private String shopId;          // FK → shop ที่ถูกรีวิว
    private String customerId;      // FK → user เจ้าของสัตว์เลี้ยงผู้รีวิว
    private int rating;             // 1–5 ดาว
    private String comment;
    private List<String> photoUrls = new ArrayList<>(); // รูปประกอบรีวิว 0–3 รูป (ไม่บังคับ)
    private Instant createdAt;
    private Instant editedAt;       // null = ยังไม่เคยแก้ไข
    private ContentVisibility visibility = ContentVisibility.VISIBLE; // ผู้ดูแลระบบซ่อน/ลบได้เมื่อถูกรายงาน

    public Review() {}

    public Review(String bookingId, String shopId, String customerId, int rating, String comment, Instant createdAt) {
        this.bookingId = bookingId;
        this.shopId = shopId;
        this.customerId = customerId;
        this.rating = rating;
        this.comment = comment;
        this.createdAt = createdAt;
    }

    public String getId() { return id; }
    public String getBookingId() { return bookingId; }
    public String getShopId() { return shopId; }
    public String getCustomerId() { return customerId; }
    public int getRating() { return rating; }
    public String getComment() { return comment; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getEditedAt() { return editedAt; }

    /** ลูกค้าแก้รีวิว (คะแนน ข้อความ รูป) */
    public void edit(int rating, String comment, List<String> photoUrls, Instant at) {
        this.rating = rating;
        this.comment = comment;
        setPhotoUrls(photoUrls);
        this.editedAt = at;
    }

    public List<String> getPhotoUrls() { return photoUrls == null ? List.of() : photoUrls; }
    public void setPhotoUrls(List<String> photoUrls) { this.photoUrls = photoUrls == null ? new ArrayList<>() : new ArrayList<>(photoUrls); }

    public ContentVisibility getVisibility() { return visibility == null ? ContentVisibility.VISIBLE : visibility; }
    public void setVisibility(ContentVisibility visibility) { this.visibility = visibility; }
    public boolean isVisible() { return ContentVisibility.isVisible(visibility); }
}
