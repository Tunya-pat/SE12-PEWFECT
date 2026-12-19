package com.example.project.review;

import java.time.Instant;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * รายงานรีวิว/ผลประเมินที่ไม่เหมาะสม ส่งให้ผู้ดูแลระบบพิจารณา
 * (ใช้ตารางเดียวกันทั้งสองแบบ แยกด้วย targetType)
 */
@Document(collection = "content_reports")
public class ContentReport {
    @Id
    private String id;
    @Indexed
    private ReportTarget targetType;
    @Indexed
    private String targetId;        // review_id หรือ evaluation_id
    private String bookingId;
    private String shopId;
    private String reporterId;      // PLACEHOLDER: demo_users
    private String reason;          // หมวดเหตุผลที่เลือก
    private String detail;          // รายละเอียดเพิ่มเติม (ไม่บังคับ)
    @Indexed
    private ReportStatus status = ReportStatus.PENDING;
    private String decisionNote;
    private String decidedBy;       // id บัญชีผู้ดูแลระบบ (ระบบสมาชิกจริง)
    private String decidedByName;
    private Instant createdAt;
    private Instant decidedAt;

    public ContentReport() {}

    public ContentReport(ReportTarget targetType, String targetId, String bookingId, String shopId,
                         String reporterId, String reason, String detail, Instant createdAt) {
        this.targetType = targetType;
        this.targetId = targetId;
        this.bookingId = bookingId;
        this.shopId = shopId;
        this.reporterId = reporterId;
        this.reason = reason;
        this.detail = detail;
        this.createdAt = createdAt;
    }

    public void decide(ReportStatus status, String note, String adminId, String adminName, Instant at) {
        this.status = status;
        this.decisionNote = note;
        this.decidedBy = adminId;
        this.decidedByName = adminName;
        this.decidedAt = at;
    }

    /** คืนการแสดงผลรายการที่เคยซ่อนชั่วคราว (เก็บหมายเหตุการซ่อนเดิมไว้ต่อท้าย) */
    public void restore(String note, String adminId, String adminName, Instant at) {
        String previous = decisionNote == null || decisionNote.isEmpty() ? "" : " (ซ่อนเพราะ: " + decisionNote + ")";
        this.status = ReportStatus.RESTORED;
        this.decisionNote = (note == null || note.isEmpty() ? "คืนการแสดงผล" : note) + previous;
        this.decidedBy = adminId;
        this.decidedByName = adminName;
        this.decidedAt = at;
    }

    public String getId() { return id; }
    public ReportTarget getTargetType() { return targetType; }
    public String getTargetId() { return targetId; }
    public String getBookingId() { return bookingId; }
    public String getShopId() { return shopId; }
    public String getReporterId() { return reporterId; }
    public String getReason() { return reason; }
    public String getDetail() { return detail; }
    public ReportStatus getStatus() { return status; }
    public String getDecisionNote() { return decisionNote; }
    public String getDecidedBy() { return decidedBy; }
    public String getDecidedByName() { return decidedByName; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getDecidedAt() { return decidedAt; }
}
