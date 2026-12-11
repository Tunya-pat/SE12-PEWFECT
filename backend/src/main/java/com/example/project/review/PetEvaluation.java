package com.example.project.review;

import java.time.Instant;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * ตาราง Pet_Evaluation — ผลประเมินสัตว์เลี้ยงโดยพนักงานร้านหลังให้บริการ (1 การจองประเมินได้ 1 ครั้ง)
 * แสดงในหน้าโปรไฟล์สัตว์เลี้ยง เพื่อให้เจ้าของและร้านอื่นเห็นนิสัยและสุขภาพของน้อง
 */
@Document(collection = "pet_evaluations")
public class PetEvaluation {
    public static final int MIN_SCORE = 1;
    public static final int MAX_SCORE = 5;

    @Id
    private String id;              // evaluation_id
    @Indexed(unique = true)
    private String bookingId;       // FK → bookings
    @Indexed
    private String petId;           // FK → pets (PLACEHOLDER)
    private String shopId;
    private String staffId;         // พนักงานผู้ประเมิน
    private int behaviorScore;      // ความเชื่อฟัง/พฤติกรรม 1–5
    private int friendlinessScore;  // ความเป็นมิตรกับคนและสัตว์อื่น 1–5
    private int healthScore;        // สุขภาพและความสะอาดโดยรวม 1–5
    private String note;
    private Instant createdAt;
    private ContentVisibility visibility = ContentVisibility.VISIBLE; // ผู้ดูแลระบบซ่อน/ลบได้เมื่อถูกรายงาน

    public PetEvaluation() {}

    public PetEvaluation(String bookingId, String petId, String shopId, String staffId,
                         int behaviorScore, int friendlinessScore, int healthScore, String note, Instant createdAt) {
        this.bookingId = bookingId;
        this.petId = petId;
        this.shopId = shopId;
        this.staffId = staffId;
        this.behaviorScore = behaviorScore;
        this.friendlinessScore = friendlinessScore;
        this.healthScore = healthScore;
        this.note = note;
        this.createdAt = createdAt;
    }

    public String getId() { return id; }
    public String getBookingId() { return bookingId; }
    public String getPetId() { return petId; }
    public String getShopId() { return shopId; }
    public String getStaffId() { return staffId; }
    public int getBehaviorScore() { return behaviorScore; }
    public int getFriendlinessScore() { return friendlinessScore; }
    public int getHealthScore() { return healthScore; }
    public String getNote() { return note; }
    public Instant getCreatedAt() { return createdAt; }

    public ContentVisibility getVisibility() { return visibility == null ? ContentVisibility.VISIBLE : visibility; }
    public void setVisibility(ContentVisibility visibility) { this.visibility = visibility; }
    public boolean isVisible() { return ContentVisibility.isVisible(visibility); }

    /** คะแนนเฉลี่ยของการประเมินครั้งนี้ (ทศนิยม 1 ตำแหน่ง) */
    public double getAverageScore() {
        return Math.round((behaviorScore + friendlinessScore + healthScore) / 3.0 * 10) / 10.0;
    }
}
