package com.example.project.admin.review;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import com.example.project.common.ApiException;
import com.example.project.domain.payment.ConfirmationSource;
import com.example.project.domain.payment.Payment;
import com.example.project.domain.payment.PaymentProof;
import com.example.project.domain.payment.PaymentStatus;
import com.example.project.domain.payment.PaymentType;
import com.example.project.domain.payment.ReviewStatus;
import com.example.project.domain.payment.VerificationOutcome;
import com.example.project.domain.payment.VerificationStatus;

class AdminReviewTest {
    private static final Instant NOW = Instant.parse("2026-12-07T03:00:00Z");

    private static Payment awaitingReview() {
        Payment p = Payment.create("P1", "B1", "CUS-001", "SHP-01", PaymentType.DEPOSIT, NOW);
        p.submitProof(new PaymentProof("PR1", "/s", "F1", "image/png", NOW, null, null), new BigDecimal("401"), NOW);
        p.applyVerification("PR1", new VerificationOutcome(VerificationStatus.INCONCLUSIVE, "MOCK", null, null, "อ่านไม่ได้", null), NOW);
        return p;
    }

    @Test
    void adminConfirmMarksPaymentConfirmedByAdmin() {
        Payment p = awaitingReview();
        p.approveByAdmin("ADM-001", "Statement KBank ref 0012345", "ตรวจกับ statement แล้ว", NOW);
        assertThat(p.getStatus()).isEqualTo(PaymentStatus.CONFIRMED);
        assertThat(p.getConfirmationSource()).isEqualTo(ConfirmationSource.ADMIN);
        assertThat(p.getConfirmedBy()).isEqualTo("ADM-001");
        assertThat(p.getOpenBookingId()).isNull();
        assertThat(p.latestProof().getReviewStatus()).isEqualTo(ReviewStatus.APPROVED);
        assertThat(p.latestProof().getAdminEvidence()).isEqualTo("Statement KBank ref 0012345");
    }

    @Test
    void adminRejectLetsCustomerResubmit() {
        Payment p = awaitingReview();
        p.rejectByAdmin("ADM-001", "ภาพสลิปไม่ชัด กรุณาส่งใหม่", null, NOW);
        assertThat(p.getStatus()).isEqualTo(PaymentStatus.REJECTED);
        assertThat(p.latestProof().getReviewStatus()).isEqualTo(ReviewStatus.REJECTED);
        assertThat(p.latestProof().getRejectionReason()).isEqualTo("ภาพสลิปไม่ชัด กรุณาส่งใหม่");
        p.submitProof(new PaymentProof("PR2", "/s", "F2", "image/png", NOW, null, null), new BigDecimal("401"), NOW);
        assertThat(p.getStatus()).isEqualTo(PaymentStatus.PENDING);
        assertThat(p.getProofs()).hasSize(2);
    }

    @Test
    void cannotDecideTwiceOrDecideAutoConfirmedPayment() {
        Payment p = awaitingReview();
        p.approveByAdmin("ADM-001", "ref", null, NOW);
        assertThatThrownBy(() -> p.rejectByAdmin("ADM-002", "เปลี่ยนใจ", null, NOW))
            .isInstanceOf(ApiException.class).hasMessageContaining("CONFIRMED");

        Payment auto = Payment.create("P2", "B2", "CUS-001", "SHP-01", PaymentType.FULL, NOW);
        auto.submitProof(new PaymentProof("PR1", "/s", "F1", "image/png", NOW, null, null), new BigDecimal("801"), NOW);
        auto.applyVerification("PR1", new VerificationOutcome(VerificationStatus.MISMATCH, "MOCK", "R", null, null, "ยอดไม่ตรง"), NOW);
        assertThat(auto.isAwaitingAdmin()).isFalse();
        assertThatThrownBy(() -> auto.approveByAdmin("ADM-001", "ref", null, NOW)).isInstanceOf(ApiException.class);
    }
}
