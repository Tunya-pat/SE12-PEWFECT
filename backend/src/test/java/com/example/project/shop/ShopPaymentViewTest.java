package com.example.project.shop;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

import com.example.project.payment.model.Payment;
import com.example.project.payment.model.PaymentProof;
import com.example.project.payment.model.PaymentType;
import com.example.project.payment.model.VerificationOutcome;
import com.example.project.payment.model.VerificationStatus;

/** S5 Payment — สถานะการชำระที่ร้านค้าเห็น */
class ShopPaymentViewTest {
    private static final Instant T0 = Instant.parse("2026-12-07T03:00:00Z");
    private static final BigDecimal NET = new BigDecimal("801");

    private static Payment payment(String id, PaymentType type, String amount, VerificationStatus outcome, Instant at) {
        Payment p = Payment.create(id, "B1", "CUS-001", "SHP-01", type, at);
        p.submitProof(new PaymentProof("PR-" + id, "/s", "F", "image/png", at, null, null), new BigDecimal(amount), at);
        if (outcome != null) {
            p.applyVerification("PR-" + id, new VerificationOutcome(outcome, "MOCK", "REF-" + id, null, null,
                outcome == VerificationStatus.MISMATCH ? "ยอดไม่ตรง" : null), at);
        }
        return p;
    }

    @Test // ยังไม่มีการจ่าย → มัดจำ 401 และคงเหลือ 400 รอชำระ, ค้างชำระ 801
    void noPaymentsMeansBothPartsPending() {
        ShopPaymentView.Result r = ShopPaymentView.of(NET, List.of());
        assertThat(r.deposit().amount()).isEqualByComparingTo("401");
        assertThat(r.balance().amount()).isEqualByComparingTo("400");
        assertThat(r.overall()).isEqualTo(ShopPayStatus.PENDING);
        assertThat(r.outstandingAmount()).isEqualByComparingTo("801");
        assertThat(r.partiallyPaid()).isFalse();
    }

    @Test // มัดจำยืนยันแล้ว → ชำระบางส่วน (จ่าย 401 ค้าง 400) ยังไม่ถือว่าครบ
    void confirmedDepositIsPartiallyPaidNotFullyPaid() {
        ShopPaymentView.Result r = ShopPaymentView.of(NET, List.of(payment("D", PaymentType.DEPOSIT, "401", VerificationStatus.VERIFIED, T0)));
        assertThat(r.deposit().status()).isEqualTo(ShopPayStatus.CONFIRMED);
        assertThat(r.balance().status()).isEqualTo(ShopPayStatus.PENDING);
        assertThat(r.overall()).isEqualTo(ShopPayStatus.PENDING);
        assertThat(r.partiallyPaid()).isTrue();
        assertThat(r.paidAmount()).isEqualByComparingTo("401");
        assertThat(r.outstandingAmount()).isEqualByComparingTo("400");
        assertThat(r.lastConfirmedAt()).isEqualTo(T0);
    }

    @Test // งวด BALANCE ตรวจไม่ได้ (INCONCLUSIVE) → ร้านเห็นสถานะ "รอตรวจสอบ"
    void balanceUnderReviewShowsReview() {
        ShopPaymentView.Result r = ShopPaymentView.of(NET, List.of(
            payment("D", PaymentType.DEPOSIT, "401", VerificationStatus.VERIFIED, T0),
            payment("B", PaymentType.BALANCE, "400", VerificationStatus.INCONCLUSIVE, T0.plusSeconds(60))));
        assertThat(r.balance().status()).isEqualTo(ShopPayStatus.PENDING_REVIEW);
        assertThat(r.overall()).isEqualTo(ShopPayStatus.PENDING_REVIEW);
    }

    @Test // จ่าย FULL ยืนยันแล้ว → ครอบคลุมทั้งมัดจำและคงเหลือ ค้างชำระ 0
    void fullPaymentCoversBothParts() {
        ShopPaymentView.Result r = ShopPaymentView.of(NET, List.of(payment("F", PaymentType.FULL, "801", VerificationStatus.VERIFIED, T0)));
        assertThat(r.deposit().viaFull()).isTrue();
        assertThat(r.balance().viaFull()).isTrue();
        assertThat(r.overall()).isEqualTo(ShopPayStatus.CONFIRMED);
        assertThat(r.outstandingAmount()).isEqualByComparingTo("0");
    }

    @Test // FULL ถูกปฏิเสธ แล้วจ่ายมัดจำใหม่ → ใช้สถานะของมัดจำใหม่ ไม่ค้างเป็น REJECTED จากรายการเก่า
    void rejectedFullThenNewDepositFollowsDepositTrack() {
        ShopPaymentView.Result r = ShopPaymentView.of(NET, List.of(
            payment("F", PaymentType.FULL, "801", VerificationStatus.MISMATCH, T0),
            payment("D", PaymentType.DEPOSIT, "401", null, T0.plusSeconds(60))));   // กำลังตรวจอัตโนมัติ
        assertThat(r.deposit().viaFull()).isFalse();
        assertThat(r.deposit().status()).isEqualTo(ShopPayStatus.PENDING_REVIEW);
        assertThat(r.overall()).isEqualTo(ShopPayStatus.PENDING_REVIEW);   // ไม่ค้างเป็น REJECTED จาก FULL เก่า
    }
}
