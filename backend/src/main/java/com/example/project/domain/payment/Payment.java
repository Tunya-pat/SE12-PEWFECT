package com.example.project.domain.payment;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Version;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;
import com.example.project.common.ApiException;

/**
 * การชำระเงิน 1 งวดของการจอง (S5)
 * การเปลี่ยนสถานะทำผ่านเมธอดของคลาสนี้เท่านั้น — กฎอยู่ที่เดียว
 */
@Document(collection = "payments")
public class Payment {
    @Id
    private String paymentId;
    /** กันสองคนแก้เอกสารเดียวกันพร้อมกัน (optimistic locking) */
    @Version
    private Long version;

    private String bookingId;
    /** เก็บสำเนาจาก Booking ไว้ เพื่อให้ค้นตามลูกค้า/ร้านได้โดยไม่ต้องไปถาม S4 ทุกครั้ง */
    private String customerId;
    private String shopId;

    private PaymentType paymentType;
    @Field(targetType = FieldType.DECIMAL128)
    private BigDecimal amount;
    private String currency = "THB";
    private PaymentStatus status;

    private ConfirmationSource confirmationSource;
    private String confirmedBy;
    private Instant confirmedAt;

    /**
     * = bookingId ขณะมีสลิปรอตรวจ (PENDING / PENDING_REVIEW) ไม่เช่นนั้นไม่มีค่า
     * มี unique index → การจองหนึ่งมีงวดที่รอตรวจได้ครั้งละ 1 งวด แม้กดส่งซ้ำพร้อมกัน
     */
    private String openBookingId;

    /**
     * ShopPayout ที่รวมงวดนี้ไปจ่ายร้านแล้ว (ไม่มีค่า = ยังไม่ได้จ่ายร้าน)
     * ตั้งค่าด้วย update แบบมีเงื่อนไขใน PayoutService เท่านั้น → งวดหนึ่งถูกจ่ายร้านได้ครั้งเดียว
     */
    private String payoutId;

    private List<PaymentProof> proofs = new ArrayList<>();
    private Instant createdAt;
    private Instant updatedAt;

    /** ผู้ยืนยันเมื่อระบบตรวจสลิปอัตโนมัติผ่าน */
    public static final String SYSTEM_USER = "SYSTEM";

    public Payment() {}

    public static Payment create(String paymentId, String bookingId, String customerId, String shopId, PaymentType type, Instant now) {
        Payment p = new Payment();
        p.paymentId = paymentId;
        p.bookingId = bookingId;
        p.customerId = customerId;
        p.shopId = shopId;
        p.paymentType = type;
        p.createdAt = now;
        p.updatedAt = now;
        return p;
    }

    public boolean isOpen() {
        return status == PaymentStatus.PENDING || status == PaymentStatus.PENDING_REVIEW;
    }

    /** ลูกค้าส่งสลิป: ได้เฉพาะงวดใหม่ หรืองวดที่ถูกปฏิเสธ (ส่งใหม่) */
    public void submitProof(PaymentProof proof, BigDecimal amount, Instant now) {
        if (isOpen()) throw ApiException.conflict("PAYMENT_UNDER_REVIEW", "มีสลิปของงวดนี้รอตรวจสอบอยู่แล้ว");
        if (status == PaymentStatus.CONFIRMED) throw ApiException.conflict("PAYMENT_ALREADY_CONFIRMED", "งวดนี้ชำระเรียบร้อยแล้ว");
        proof.setAttemptNo(proofs.size() + 1);
        proofs.add(proof);
        this.amount = amount;
        this.status = PaymentStatus.PENDING;
        this.openBookingId = bookingId;
        this.updatedAt = now;
    }

    /**
     * ใส่ผลตรวจสลิปของ proof ล่าสุด แล้วเปลี่ยนสถานะงวด
     *  VERIFIED → CONFIRMED (ยืนยันโดยระบบ), MISMATCH → REJECTED, INCONCLUSIVE/ERROR → PENDING_REVIEW (รอ admin)
     */
    public void applyVerification(String proofId, VerificationOutcome outcome, Instant now) {
        PaymentProof proof = latestProof();
        if (status != PaymentStatus.PENDING || proof == null || !proof.getProofId().equals(proofId)) {
            throw ApiException.conflict("VERIFICATION_NOT_APPLICABLE", "สลิปนี้ไม่อยู่ในสถานะรอตรวจอัตโนมัติ");
        }
        proof.recordVerification(outcome, now);
        switch (outcome.status()) {
            case VERIFIED -> {
                this.status = PaymentStatus.CONFIRMED;
                this.confirmationSource = ConfirmationSource.API;
                this.confirmedBy = SYSTEM_USER;
                this.confirmedAt = now;
                this.openBookingId = null;
            }
            case MISMATCH -> {
                this.status = PaymentStatus.REJECTED;
                this.openBookingId = null;
            }
            case INCONCLUSIVE, ERROR -> this.status = PaymentStatus.PENDING_REVIEW;
            case PENDING -> throw new IllegalArgumentException("ผลตรวจต้องไม่เป็น PENDING");
        }
        this.updatedAt = now;
    }

    /** admin ตัดสินได้เฉพาะงวดที่รอตรวจ (PENDING_REVIEW หรือ PENDING ที่ตรวจอัตโนมัติไม่สำเร็จ) */
    public boolean isAwaitingAdmin() {
        return (status == PaymentStatus.PENDING_REVIEW || status == PaymentStatus.PENDING) && latestProof() != null;
    }

    private void requireAwaitingAdmin() {
        if (!isAwaitingAdmin()) {
            throw ApiException.conflict("NOT_AWAITING_REVIEW", "รายการนี้ไม่อยู่ในสถานะรอตรวจสอบ (สถานะปัจจุบัน: " + status + ")");
        }
    }

    /** admin ยืนยันการชำระ — ต้องมีหลักฐานการรับเงินจริง */
    public void approveByAdmin(String adminId, String evidence, String notes, Instant now) {
        requireAwaitingAdmin();
        latestProof().recordReview(ReviewStatus.APPROVED, adminId, evidence, notes, null, now);
        this.status = PaymentStatus.CONFIRMED;
        this.confirmationSource = ConfirmationSource.ADMIN;
        this.confirmedBy = adminId;
        this.confirmedAt = now;
        this.openBookingId = null;
        this.updatedAt = now;
    }

    /** admin ปฏิเสธสลิป — ลูกค้าส่งสลิปใหม่ในงวดเดิมได้ */
    public void rejectByAdmin(String adminId, String reason, String notes, Instant now) {
        requireAwaitingAdmin();
        latestProof().recordReview(ReviewStatus.REJECTED, adminId, null, notes, reason, now);
        this.status = PaymentStatus.REJECTED;
        this.openBookingId = null;
        this.updatedAt = now;
    }

    public PaymentProof latestProof() {
        return proofs.isEmpty() ? null : proofs.get(proofs.size() - 1);
    }

    public String getPaymentId() { return paymentId; }
    public Long getVersion() { return version; }
    public String getBookingId() { return bookingId; }
    public String getCustomerId() { return customerId; }
    public String getShopId() { return shopId; }
    public PaymentType getPaymentType() { return paymentType; }
    public BigDecimal getAmount() { return amount; }
    public String getCurrency() { return currency; }
    public PaymentStatus getStatus() { return status; }
    public ConfirmationSource getConfirmationSource() { return confirmationSource; }
    public String getConfirmedBy() { return confirmedBy; }
    public Instant getConfirmedAt() { return confirmedAt; }
    public String getOpenBookingId() { return openBookingId; }
    public String getPayoutId() { return payoutId; }
    public List<PaymentProof> getProofs() { return Collections.unmodifiableList(proofs); }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
