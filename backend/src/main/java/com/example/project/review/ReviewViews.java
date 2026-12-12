package com.example.project.review;

import java.time.Instant;
import java.util.List;

/** รูปแบบข้อมูลที่ส่งให้หน้าเว็บ (รวมชื่อผู้ใช้/ร้านจากตาราง placeholder) */
public final class ReviewViews {
    private ReviewViews() {}

    public record ReplyView(String id, String staffId, String staffName, String message, Instant createdAt,
                            Instant editedAt) {}

    /** visibility = ผลตัดสินของผู้ดูแลระบบ, reportPending = มีรายงานที่รอผู้ดูแลตรวจสอบอยู่ */
    public record ReviewView(String id, String bookingId, String shopId, String customerId, String customerName,
                             String petName, int rating, String comment, List<String> photoUrls, Instant createdAt, ReplyView reply,
                             ContentVisibility visibility, String visibilityLabel, boolean reportPending,
                             Instant editedAt, Instant editableUntil) {}

    /** สถานะรีวิวของการจอง 1 รายการ: ใช้ตัดสินว่าหน้าเว็บจะแสดงฟอร์มรีวิวหรือรีวิวที่เขียนแล้ว */
    public record BookingReviewState(String bookingId, boolean serviceCompleted, ReviewView review, ShopRating shopRating) {}

    /** ผลลัพธ์หลังโพสต์รีวิว (ขั้น 3.8 Review posted) พร้อมคะแนนเฉลี่ยร้านที่คำนวณใหม่ */
    public record ReviewPosted(ReviewView review, ShopRating shopRating) {}

    public record EvaluationView(String id, String bookingId, String petId, String shopId, String shopName,
                                 String staffId, String staffName, int behaviorScore, int friendlinessScore,
                                 int healthScore, double averageScore, String note, Instant createdAt,
                                 ContentVisibility visibility, String visibilityLabel, boolean reportPending) {}

    /** สถานะการประเมินของการจอง 1 รายการ */
    public record BookingEvaluationState(String bookingId, String petId, boolean serviceCompleted, EvaluationView evaluation) {}

    /** หน้าโปรไฟล์สัตว์เลี้ยง: ข้อมูลน้อง + ค่าเฉลี่ยและประวัติผลประเมินทุกครั้ง (ใหม่สุดก่อน) */
    public record PetProfileView(String petId, String name, String species, String ownerId, String ownerName,
                                 int evaluationCount, Double averageBehavior, Double averageFriendliness,
                                 Double averageHealth, Double averageOverall, List<EvaluationView> evaluations) {}

    public record PetSummary(String petId, String name, String species, int evaluationCount, Double averageOverall) {}

    /** รายการรายงาน 1 รายการในหน้าผู้ดูแลระบบ (รวมเนื้อหาที่ถูกรายงานไว้ให้อ่านประกอบการตัดสิน) */
    public record AdminReportView(String id, ReportTarget targetType, String targetId, String bookingId,
                                  String shopId, String shopName, String petName,
                                  String authorName, String reporterName, String reason, String detail,
                                  ReportStatus status, String statusLabel, Instant createdAt,
                                  String decisionNote, String decidedByName, Instant decidedAt,
                                  Integer rating, Integer behaviorScore, Integer friendlinessScore, Integer healthScore,
                                  String content, ContentVisibility contentVisibility) {}

    public record ReportCounts(long pendingReviews, long pendingEvaluations) {}
}
