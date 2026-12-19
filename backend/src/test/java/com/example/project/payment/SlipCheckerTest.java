package com.example.project.payment;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;

import com.example.project.payment.verification.SlipReadResult;
import com.example.project.payment.service.SlipChecker;
import com.example.project.payment.model.PaymentProof;
import com.example.project.payment.model.Payment;
import com.example.project.payment.model.VerificationStatus;
import com.example.project.payment.model.VerificationOutcome;
import com.example.project.payment.model.PaymentStatus;
import com.example.project.payment.model.PaymentType;
import com.example.project.payment.model.ReviewStatus;

/** S5 Payment — ตรวจสอบสลิป */
class SlipCheckerTest {
    private static final String PAWFECT = "1234567890";
    private static final BigDecimal DUE = new BigDecimal("401");

    private static SlipReadResult read(String amount, String account) {
        return new SlipReadResult(true, "TEST", "REF123", new BigDecimal(amount), account, "Pawfect", LocalDateTime.now(), null);
    }

    // ยอด 401 ตรงกับยอดที่ต้องจ่าย และโอนเข้าบัญชี Pawfect → VERIFIED พร้อมเก็บเลขอ้างอิง
    @Test
    void verifiedWhenAmountAndAccountMatch() { 
        var o = SlipChecker.decide(read("401.00", "xxx-x-x6789-x"), DUE, PAWFECT);
        assertThat(o.status()).isEqualTo(VerificationStatus.VERIFIED);
        assertThat(o.result().destinationVerified()).isTrue();
        assertThat(o.transactionReference()).isEqualTo("REF123");
    }
    
    // ยอดในสลิป 391 ไม่ตรงกับ 401 → MISMATCH และเหตุผลระบุทั้งสองยอด
    @Test
    void mismatchWhenAmountDiffers() {
        var o = SlipChecker.decide(read("391", "xxx-x-x6789-x"), DUE, PAWFECT);
        assertThat(o.status()).isEqualTo(VerificationStatus.MISMATCH);
        assertThat(o.rejectionReason()).contains("391").contains("401");
    }

    @Test // ยอดถูก แต่โอนเข้าบัญชีอื่น (x5555) → MISMATCH และบัญชีปลายทางไม่ถูกต้อง
    void mismatchWhenPaidToAnotherAccount() {
        var o = SlipChecker.decide(read("401", "xxx-x-x5555-x"), DUE, PAWFECT);
        assertThat(o.status()).isEqualTo(VerificationStatus.MISMATCH);
        assertThat(o.result().destinationVerified()).isFalse();
    }

    @Test // อ่าน QR ไม่ได้ หรือสลิปไม่มีเลขอ้างอิง → INCONCLUSIVE (ส่งให้ Admin ตรวจ)
    void inconclusiveWhenUnreadableOrMissingReference() {
        assertThat(SlipChecker.decide(SlipReadResult.unreadable("TEST", "ไม่พบ QR"), DUE, PAWFECT).status())
            .isEqualTo(VerificationStatus.INCONCLUSIVE);
        var noRef = new SlipReadResult(true, "TEST", " ", DUE, "xxx-x-x6789-x", "P", null, null);
        assertThat(SlipChecker.decide(noRef, DUE, PAWFECT).status()).isEqualTo(VerificationStatus.INCONCLUSIVE);
    }

    @Test // เทียบเลขบัญชีที่ปิดบางหลัก: ตรงทุกหลักที่เห็น = ตรง, เห็นน้อยกว่า 4 หลักหรือความยาวไม่เท่า = ไม่ตรง
    void accountMatchingHandlesMaskedDigits() {
        assertThat(SlipChecker.accountMatches(PAWFECT, "123-4-56789-0")).isTrue();
        assertThat(SlipChecker.accountMatches(PAWFECT, "xxx-x-x6789-x")).isTrue();
        assertThat(SlipChecker.accountMatches(PAWFECT, "xxx-x-x6788-x")).isFalse();
        assertThat(SlipChecker.accountMatches(PAWFECT, "xxx-x-xxxx9-x")).isFalse();   // เทียบได้น้อยกว่า 4 หลัก
        assertThat(SlipChecker.accountMatches(PAWFECT, "xxx-x-x6789")).isFalse();      // ความยาวไม่เท่ากัน
    }

    @Test // ผลตรวจ → สถานะ: VERIFIED=CONFIRMED, MISMATCH=REJECTED, INCONCLUSIVE/ERROR=PENDING_REVIEW (รอ Admin)
    void paymentStatusFollowsVerificationOutcome() {
        Instant now = Instant.parse("2026-12-07T03:00:00Z");
        var cases = new Object[][]{
            {VerificationStatus.VERIFIED, PaymentStatus.CONFIRMED, ReviewStatus.NOT_REQUIRED, null},
            {VerificationStatus.MISMATCH, PaymentStatus.REJECTED, ReviewStatus.NOT_REQUIRED, null},
            {VerificationStatus.INCONCLUSIVE, PaymentStatus.PENDING_REVIEW, ReviewStatus.PENDING, "B1"},
            {VerificationStatus.ERROR, PaymentStatus.PENDING_REVIEW, ReviewStatus.PENDING, "B1"},
        };
        for (Object[] c : cases) {
            Payment p = Payment.create("P1", "B1", "CUS-001", "SHP-01", PaymentType.DEPOSIT, now);
            p.submitProof(new PaymentProof("PR1", "/s", "F1", "image/png", now, null, null), DUE, now);
            p.applyVerification("PR1", new VerificationOutcome((VerificationStatus) c[0], "TEST", "REF", null, "f", "r"), now);
            assertThat(p.getStatus()).as(c[0].toString()).isEqualTo(c[1]);
            assertThat(p.latestProof().getReviewStatus()).as(c[0].toString()).isEqualTo(c[2]);
            assertThat(p.getOpenBookingId()).as(c[0].toString()).isEqualTo(c[3]);
        }
    }
}
