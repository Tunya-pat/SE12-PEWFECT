package com.example.project.customer;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import com.example.project.payment.model.ConfirmationSource;
import com.example.project.payment.model.Payment;
import com.example.project.payment.model.PaymentProof;
import com.example.project.payment.service.PaymentRules;
import com.example.project.payment.model.PaymentStatus;
import com.example.project.payment.model.PaymentType;
import com.example.project.payment.model.ReviewStatus;
import com.example.project.payment.model.VerificationResult;
import com.example.project.payment.model.VerificationStatus;

public final class PaymentDtos {
    private PaymentDtos() {}

    public record ProofResponse(
        String proofId, int attemptNo, String slipUrl, Instant submittedAt, LocalDateTime transferredAt, String note,
        ReviewStatus reviewStatus, String rejectionReason, Instant reviewedAt,
        VerificationStatus verificationStatus, Instant verifiedAt, VerificationResult verificationResult, String failureReason
    ) {
        static ProofResponse of(PaymentProof p) {
            return new ProofResponse(p.getProofId(), p.getAttemptNo(), p.getSlipUrl(), p.getSubmittedAt(), p.getTransferredAt(),
                p.getNote(), p.getReviewStatus(), p.getRejectionReason(), p.getReviewedAt(), p.getVerificationStatus(),
                p.getVerifiedAt(), p.getVerificationResult(), p.getFailureReason());
        }
    }

    public record PaymentResponse(
        String paymentId, String bookingId, String shopId, PaymentType paymentType, BigDecimal amount, String currency,
        PaymentStatus status, ConfirmationSource confirmationSource, Instant confirmedAt,
        Instant createdAt, Instant updatedAt, List<ProofResponse> proofs
    ) {
        static PaymentResponse of(Payment p) {
            return new PaymentResponse(p.getPaymentId(), p.getBookingId(), p.getShopId(), p.getPaymentType(), p.getAmount(),
                p.getCurrency(), p.getStatus(), p.getConfirmationSource(), p.getConfirmedAt(), p.getCreatedAt(), p.getUpdatedAt(),
                p.getProofs().stream().map(ProofResponse::of).toList());
        }
    }

    /** ภาพรวมการชำระเงินของการจอง 1 รายการ — ใช้กับหน้าชำระเงิน/ติดตามสถานะ */
    public record BookingPaymentSummary(
        String bookingId, String shopId, String bookingStatus,
        BigDecimal netAmount, BigDecimal depositAmount, BigDecimal paidAmount, BigDecimal outstandingAmount,
        PaymentRules.Stage stage, List<PaymentType> allowedTypes, boolean canSubmit, String cannotSubmitReason,
        List<PaymentResponse> payments
    ) {}

    /** การจองของลูกค้า + ภาพรวมการชำระเงิน — ใช้กับหน้า "การจองของฉัน" */
    public record CustomerBookingPayment(
        String bookingId, String shopId, String shopName, String serviceName, String petName, String petBreed,
        LocalDateTime appointmentAt, BigDecimal totalPrice, BigDecimal discountAmount, BookingPaymentSummary payment
    ) {}
}
