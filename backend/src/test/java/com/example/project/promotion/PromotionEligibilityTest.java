package com.example.project.promotion;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

import com.example.project.external.catalog.CatalogBooking;
import com.example.project.promotion.model.ApprovalStatus;
import com.example.project.promotion.model.DiscountType;
import com.example.project.promotion.model.Promotion;
import com.example.project.promotion.model.PromotionStatus;
import com.example.project.promotion.support.PromotionEligibility;

/** S6 Promotion — เงื่อนไขโปรโมชั่นและการคำนวณส่วนลด (PROMO-01..05) */
class PromotionEligibilityTest {
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 18);

    /** โปรโมชั่นที่ "ใช้ได้ทุกเงื่อนไข" — แต่ละเทสเปลี่ยนแค่ค่าที่ต้องการ */
    private static Promotion promo(DiscountType type, String value, Integer maxDiscount, int minSpend,
                                   PromotionStatus status, ApprovalStatus approval, LocalDate start, LocalDate end) {
        return new Promotion("P1", "SAVE10", "ลดท้ายปี", null, type, new BigDecimal(value), minSpend, maxDiscount,
                List.of("svc-bath"), start, end, status, null, 0, "SHP-01", approval, null, null, null, null);
    }

    private static Promotion percent(String value, Integer maxDiscount) {
        return promo(DiscountType.PERCENT, value, maxDiscount, 0, PromotionStatus.ACTIVE, ApprovalStatus.APPROVED,
                TODAY.minusDays(1), TODAY.plusDays(30));
    }

    private static CatalogBooking booking(String amount) {
        return new CatalogBooking("B1", "CUS-001", "SHP-01", "น้องไข่ต้ม", List.of("svc-bath"),
                new BigDecimal(amount), null, "PENDING_PAYMENT");
    }

    // PROMO-01: ราคา 1,000 ลด 10% → ส่วนลด 100 / มีเพดาน 50 → ส่วนลดไม่เกิน 50
    @Test
    void percentDiscountIsCappedByMaxDiscount() {
        assertThat(PromotionEligibility.discountFor(percent("10", null), new BigDecimal("1000")))
                .isEqualByComparingTo("100");
        assertThat(PromotionEligibility.discountFor(percent("10", 50), new BigDecimal("1000")))
                .isEqualByComparingTo("50");
    }

    // ลดเป็นจำนวนเงิน 150 → ราคา 1,000 ได้ส่วนลด 150 / ราคา 100 ได้ส่วนลดแค่ 100 (ไม่เกินราคา)
    @Test
    void fixedDiscountNeverExceedsPrice() {
        Promotion fixed150 = promo(DiscountType.FIXED, "150", null, 0, PromotionStatus.ACTIVE, ApprovalStatus.APPROVED,
                TODAY.minusDays(1), TODAY.plusDays(30));

        assertThat(PromotionEligibility.discountFor(fixed150, new BigDecimal("1000"))).isEqualByComparingTo("150");
        assertThat(PromotionEligibility.discountFor(fixed150, new BigDecimal("100"))).isEqualByComparingTo("100");
    }

    // ข้อมูลตั้งต้น: โปรโมชั่นที่อนุมัติแล้ว เปิดใช้ อยู่ในช่วงวันที่ และตรงบริการ → ใช้ได้ (ไม่มีเงื่อนไขที่ไม่ผ่าน)
    @Test
    void validPromotionPassesAllConditions() {
        assertThat(PromotionEligibility.firstFailure(percent("10", null), booking("1000"), TODAY, Map.of())).isEmpty();
    }

    // โปรโมชั่นหมดอายุไปแล้ว (สิ้นสุดเมื่อวาน) → ใช้ไม่ได้ รหัส EXPIRED
    @Test
    void expiredPromotionCannotBeUsed() {
        Promotion expired = promo(DiscountType.PERCENT, "10", null, 0, PromotionStatus.ACTIVE, ApprovalStatus.APPROVED,
                TODAY.minusDays(30), TODAY.minusDays(1));

        assertThat(PromotionEligibility.firstFailure(expired, booking("1000"), TODAY, Map.of()).orElseThrow().code())
                .isEqualTo("EXPIRED");
    }

    // ยอดจอง 300 แต่ขั้นต่ำ 500 → ใช้ไม่ได้ รหัส MIN_SPEND_NOT_MET และบอกยอดที่ขาด
    @Test
    void minimumSpendNotMet() {
        Promotion min500 = promo(DiscountType.PERCENT, "10", null, 500, PromotionStatus.ACTIVE, ApprovalStatus.APPROVED,
                TODAY.minusDays(1), TODAY.plusDays(30));

        PromotionEligibility.Failure failure =
                PromotionEligibility.firstFailure(min500, booking("300"), TODAY, Map.of()).orElseThrow();
        assertThat(failure.code()).isEqualTo("MIN_SPEND_NOT_MET");
        assertThat(failure.message()).contains("ขาดอีก");
    }

    // ร้านปิดใช้งานโปรโมชั่น → INACTIVE / ยังไม่ผ่านการอนุมัติจากแอดมิน → NOT_APPROVED
    @Test
    void inactiveOrUnapprovedPromotionCannotBeUsed() {
        Promotion inactive = promo(DiscountType.PERCENT, "10", null, 0, PromotionStatus.INACTIVE, ApprovalStatus.APPROVED,
                TODAY.minusDays(1), TODAY.plusDays(30));
        Promotion pending = promo(DiscountType.PERCENT, "10", null, 0, PromotionStatus.ACTIVE, ApprovalStatus.PENDING,
                TODAY.minusDays(1), TODAY.plusDays(30));

        assertThat(PromotionEligibility.firstFailure(inactive, booking("1000"), TODAY, Map.of()).orElseThrow().code())
                .isEqualTo("INACTIVE");
        assertThat(PromotionEligibility.firstFailure(pending, booking("1000"), TODAY, Map.of()).orElseThrow().code())
                .isEqualTo("NOT_APPROVED");
    }
}