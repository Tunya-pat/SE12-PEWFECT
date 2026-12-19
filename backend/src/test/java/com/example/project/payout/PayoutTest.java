package com.example.project.payout;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import com.example.project.common.ApiException;
import com.example.project.external.shop.ShopInfo;
import com.example.project.payment.model.PaymentType;
import com.example.project.admin.payout.model.PayoutItem;
import com.example.project.admin.payout.model.ShopPayout;
import com.example.project.admin.payout.service.PayoutCalculator;
import com.example.project.admin.payout.model.PayoutStatus;
import com.example.project.admin.payout.model.PayoutItemStatus;
import com.example.project.admin.payout.service.TransferProofStorage;

/** S5 ShopPayout — คำนวณและบันทึกการจ่ายเงินร้าน */
class PayoutTest {
    private static final Instant NOW = Instant.parse("2026-12-07T03:00:00Z");
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 7);
    private static final ShopInfo SHOP = new ShopInfo("SHP-01", "Pawfect", "KBank", "012-3-45789-0", "Pawfect Co.");
    private static final BigDecimal RATE = new BigDecimal("8.50");

    private static PayoutItem item(String id, String amount) {
        BigDecimal a = new BigDecimal(amount);
        return new PayoutItem("I-" + id, "P-" + id, "B-" + id, PaymentType.DEPOSIT, NOW, a, PayoutCalculator.feeOf(a, RATE));
    }

    private static ShopPayout prepared() {
        return ShopPayout.prepare("PO1", SHOP, "SCH1", "FP1", RATE, TODAY.minusDays(6), TODAY,
            List.of(item("1", "401.00"), item("2", "400.00"), item("3", "295.00")), "ADM-001", NOW);
    }

    @Test //ค่าธรรมเนียมคิดทีละงวด ปัดครึ่งขึ้นที่ 2 ตำแหน่ง (401×8.5% = 34.085 → 34.09)
    void feeIsRoundedHalfUpPerPayment() {
        assertThat(PayoutCalculator.feeOf(new BigDecimal("401"), RATE)).isEqualByComparingTo("34.09");   // 34.085
        assertThat(PayoutCalculator.feeOf(new BigDecimal("295"), RATE)).isEqualByComparingTo("25.08");   // 25.075
        assertThat(PayoutCalculator.feeOf(new BigDecimal("590"), new BigDecimal("10"))).isEqualByComparingTo("59.00");
    }

    @Test //รวมรอบ gross 1,096 − fee 93.17 = net 1,002.83, สถานะ PREPARED, เก็บเลขบัญชีร้านไว้
    void prepareSumsItemsAndSnapshotsBankAccount() {
        ShopPayout o = prepared();
        assertThat(o.getGrossAmount()).isEqualByComparingTo("1096.00");
        assertThat(o.getFeeAmount()).isEqualByComparingTo("93.17");   // 34.09 + 34.00 + 25.08
        assertThat(o.getNetAmount()).isEqualByComparingTo("1002.83");
        assertThat(o.getStatus()).isEqualTo(PayoutStatus.PREPARED);
        assertThat(o.getAccountNo()).isEqualTo("012-3-45789-0");
        assertThat(o.getItems()).allMatch(i -> i.getStatus() == PayoutItemStatus.INCLUDED);
        assertThat(o.getItems().get(0).getNetAmount()).isEqualByComparingTo("366.91");
    }

    @Test //โอนล้มเหลว → FAILED, โอนใหม่ → PAID / บันทึกการโอนซ้ำหรือ FAILED หลังจ่ายแล้วไม่ได้
    void failedPayoutCanBeTransferredAgain() {
        ShopPayout o = prepared();
        o.markFailed("บัญชีปลายทางถูกปิด", "ADM-001", NOW);
        assertThat(o.getStatus()).isEqualTo(PayoutStatus.FAILED);
        assertThat(o.getItems()).allMatch(i -> i.getStatus() == PayoutItemStatus.FAILED);
        assertThatThrownBy(() -> o.markFailed("ซ้ำ", "ADM-001", NOW)).isInstanceOf(ApiException.class);

        o.recordTransfer(LocalDateTime.of(2026, 12, 7, 14, 5), "TRF-001", "/p", "F1", "image/png", null, "ADM-001", NOW);
        assertThat(o.getStatus()).isEqualTo(PayoutStatus.PAID);
        assertThat(o.getFailureReason()).isNull();
        assertThat(o.getItems()).allMatch(i -> i.getStatus() == PayoutItemStatus.PAID);
        assertThatThrownBy(() -> o.recordTransfer(LocalDateTime.of(2026, 12, 7, 14, 6), "TRF-002", "/p", "F2", "image/png", null, "ADM-001", NOW))
            .isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> o.markFailed("โอนแล้ว", "ADM-001", NOW)).isInstanceOf(ApiException.class);
    }

    @Test //ช่วงรอบต้อง เริ่ม ≤ สิ้นสุด, ไม่เกินวันนี้, ไม่เกิน 31 วัน
    void periodRules() {
        PayoutCalculator.validatePeriod(TODAY.minusDays(30), TODAY, TODAY);
        assertThatThrownBy(() -> PayoutCalculator.validatePeriod(TODAY, TODAY.minusDays(1), TODAY)).hasMessageContaining("วันเริ่ม");
        assertThatThrownBy(() -> PayoutCalculator.validatePeriod(TODAY, TODAY.plusDays(1), TODAY)).hasMessageContaining("ไม่เกินวันนี้");
        assertThatThrownBy(() -> PayoutCalculator.validatePeriod(TODAY.minusDays(31), TODAY, TODAY)).hasMessageContaining("31");
    }

    @Test // ไฟล์หลักฐานการโอนรับ PDF / JPEG ไม่รับ GIF และแสดงเลขบัญชีแบบปิด (•••• 7890)
    void proofTypeDetectedFromContentAndAccountMasked() {
        assertThat(TransferProofStorage.detectContentType("%PDF-1.7".getBytes())).isEqualTo("application/pdf");
        assertThat(TransferProofStorage.detectContentType(new byte[] {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 0})).isEqualTo("image/jpeg");
        assertThat(TransferProofStorage.detectContentType("GIF89a".getBytes())).isNull();
        assertThat(SHOP.accountMasked()).isEqualTo("•••• 7890");
    }
}
