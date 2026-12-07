package com.example.project.admin.review;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import com.example.project.domain.payment.ConfirmationSource;
import com.example.project.domain.payment.PaymentProof;
import com.example.project.domain.payment.PaymentStatus;
import com.example.project.domain.payment.PaymentType;
import com.example.project.domain.payment.ReviewStatus;
import com.example.project.domain.payment.VerificationResult;
import com.example.project.domain.payment.VerificationStatus;

public final class AdminPaymentDtos {
    private AdminPaymentDtos() {}

    public record ConfirmRequest(
        @NotBlank(message = "กรุณาระบุหลักฐานการรับเงินจริง (เช่น เลขอ้างอิง Statement)")
        @Size(max = 300, message = "หลักฐานยาวได้ไม่เกิน 300 ตัวอักษร") String evidence,
        @Size(max = 1000, message = "บันทึกยาวได้ไม่เกิน 1000 ตัวอักษร") String notes
    ) {}

    public record RejectRequest(
        @NotBlank(message = "กรุณาระบุเหตุผลการปฏิเสธ เพื่อให้ลูกค้าส่งสลิปใหม่ได้ถูกต้อง")
        @Size(min = 5, max = 500, message = "เหตุผลต้องยาว 5–500 ตัวอักษร") String reason,
        @Size(max = 1000, message = "บันทึกยาวได้ไม่เกิน 1000 ตัวอักษร") String notes
    ) {}

    /** 1 แถวในตารางตรวจสอบการชำระเงิน */
    public record AdminPaymentRow(
        String paymentId, String bookingId, String customerId, String customerName, String shopId, String bookingSummary,
        PaymentType paymentType, BigDecimal amount, PaymentStatus status, ConfirmationSource confirmationSource,
        Instant latestSubmittedAt, VerificationStatus latestVerificationStatus, ReviewStatus latestReviewStatus, int attempts
    ) {}

    /** สลิป 1 ใบแบบเต็ม (เฉพาะ admin เห็น) */
    public record AdminProof(
        String proofId, int attemptNo, String slipUrl, Instant submittedAt, LocalDateTime transferredAt, String note,
        VerificationStatus verificationStatus, String verificationProvider, String transactionReference, Instant verifiedAt,
        VerificationResult verificationResult, String failureReason,
        ReviewStatus reviewStatus, String reviewedBy, Instant reviewedAt, String rejectionReason, String adminEvidence, String adminNotes
    ) {
        static AdminProof of(PaymentProof p) {
            return new AdminProof(p.getProofId(), p.getAttemptNo(), p.getSlipUrl(), p.getSubmittedAt(), p.getTransferredAt(), p.getNote(),
                p.getVerificationStatus(), p.getVerificationProvider(), p.getTransactionReference(), p.getVerifiedAt(),
                p.getVerificationResult(), p.getFailureReason(), p.getReviewStatus(), p.getReviewedBy(), p.getReviewedAt(),
                p.getRejectionReason(), p.getAdminEvidence(), p.getAdminNotes());
        }
    }

    public record AdminPaymentDetail(
        AdminPaymentRow summary, LocalDateTime appointmentAt, BigDecimal bookingNetAmount,
        String confirmedBy, Instant confirmedAt, Instant createdAt, Instant updatedAt, boolean canDecide, List<AdminProof> proofs
    ) {}

    public record PageResponse<T>(List<T> items, int page, int size, long total) {}

    /** ตัวเลขบนการ์ดสรุปของหน้าตรวจสอบ */
    public record ReviewStats(long pendingReview, long problems, long reviewedToday, long confirmedByAdminToday) {}
}
