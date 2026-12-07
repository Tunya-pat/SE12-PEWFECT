package com.example.project.domain.payment;

import java.time.Instant;
import java.time.LocalDateTime;

/**
 * หลักฐานการโอน 1 ครั้ง — ฝังอยู่ในเอกสาร Payment (composition ใน class diagram)
 * สลิปที่ไม่ผ่านแล้วส่งใหม่ = proof ใหม่ (attemptNo เพิ่มขึ้น) ใน Payment เดิม
 */
public class PaymentProof {
    private String proofId;
    private int attemptNo;
    /** URL สำหรับเปิดรูปสลิปผ่าน API (มีตรวจสิทธิ์) */
    private String slipUrl;
    /** id ไฟล์ใน GridFS — ใช้ภายใน ไม่ส่งออกไปให้ frontend */
    private String slipFileId;
    private String slipContentType;
    private Instant submittedAt;
    /** วันเวลาที่ลูกค้าระบุว่าโอน (ไม่บังคับ) */
    private LocalDateTime transferredAt;
    private String note;

    private ReviewStatus reviewStatus = ReviewStatus.NOT_REQUIRED;
    private String rejectionReason;
    private String reviewedBy;
    private Instant reviewedAt;

    /** หลักฐานที่ admin ใช้ยืนยัน (เช่น เลขอ้างอิง statement) และบันทึกเพิ่มเติม */
    private String adminEvidence;
    private String adminNotes;

    private VerificationStatus verificationStatus = VerificationStatus.PENDING;
    private String verificationProvider;
    private String transactionReference;
    private Instant verifiedAt;
    private VerificationResult verificationResult;
    private String failureReason;

    public PaymentProof() {}

    public PaymentProof(String proofId, String slipUrl, String slipFileId, String slipContentType, Instant submittedAt,
                        LocalDateTime transferredAt, String note) {
        this.proofId = proofId;
        this.slipUrl = slipUrl;
        this.slipFileId = slipFileId;
        this.slipContentType = slipContentType;
        this.submittedAt = submittedAt;
        this.transferredAt = transferredAt;
        this.note = note;
    }

    void setAttemptNo(int attemptNo) { this.attemptNo = attemptNo; }

    /** บันทึกการตัดสินของ admin */
    void recordReview(ReviewStatus decision, String adminId, String evidence, String notes, String rejectionReason, Instant now) {
        this.reviewStatus = decision;
        this.reviewedBy = adminId;
        this.reviewedAt = now;
        this.adminEvidence = evidence;
        this.adminNotes = notes;
        if (rejectionReason != null) this.rejectionReason = rejectionReason;
    }

    /** บันทึกผลจาก SlipChecker ลงสลิปใบนี้ */
    void recordVerification(VerificationOutcome o, Instant now) {
        this.verificationStatus = o.status();
        this.verificationProvider = o.provider();
        this.transactionReference = o.transactionReference();
        this.verificationResult = o.result();
        this.verifiedAt = now;
        this.failureReason = o.failureReason();
        this.rejectionReason = o.rejectionReason();
        this.reviewStatus = o.status() == VerificationStatus.INCONCLUSIVE || o.status() == VerificationStatus.ERROR
            ? ReviewStatus.PENDING : ReviewStatus.NOT_REQUIRED;
    }

    public String getProofId() { return proofId; }
    public int getAttemptNo() { return attemptNo; }
    public String getSlipUrl() { return slipUrl; }
    public String getSlipFileId() { return slipFileId; }
    public String getSlipContentType() { return slipContentType; }
    public Instant getSubmittedAt() { return submittedAt; }
    public LocalDateTime getTransferredAt() { return transferredAt; }
    public String getNote() { return note; }
    public ReviewStatus getReviewStatus() { return reviewStatus; }
    public String getRejectionReason() { return rejectionReason; }
    public String getReviewedBy() { return reviewedBy; }
    public Instant getReviewedAt() { return reviewedAt; }
    public String getAdminEvidence() { return adminEvidence; }
    public String getAdminNotes() { return adminNotes; }
    public VerificationStatus getVerificationStatus() { return verificationStatus; }
    public String getVerificationProvider() { return verificationProvider; }
    public String getTransactionReference() { return transactionReference; }
    public Instant getVerifiedAt() { return verifiedAt; }
    public VerificationResult getVerificationResult() { return verificationResult; }
    public String getFailureReason() { return failureReason; }
}
