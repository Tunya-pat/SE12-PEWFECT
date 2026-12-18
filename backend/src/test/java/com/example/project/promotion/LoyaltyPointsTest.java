package com.example.project.promotion;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

import com.example.project.promotion.model.LoyaltyRule;
import com.example.project.promotion.model.LoyaltyRuleStatus;
import com.example.project.promotion.service.BookingDiscounts;

/** S6 Loyalty Points — คำนวณแต้มที่ได้และมูลค่าแต้ม */
class LoyaltyPointsTest {
    // ทุก 100 บาท ได้ 1 แต้ม, 1 แต้ม = 0.50 บาท, แลกได้ 10–500 แต้ม
    private static final LoyaltyRule RULE = new LoyaltyRule("R1", 100, 1, new BigDecimal("0.50"), 10, 500,
            LocalDate.of(2026, 12, 1), "OWN-001", LoyaltyRuleStatus.ACTIVE, null);

    //จ่าย 650 → 6 แต้ม (ปัดเศษทิ้ง) / จ่าย 100 พอดี → 1 แต้ม / จ่าย 99 → 0 แต้ม
    @Test
    void earnsPointsPerSpendingStepRoundedDown() {
        assertThat(BookingDiscounts.pointsToEarn(RULE, new BigDecimal("650"))).isEqualTo(6);
        assertThat(BookingDiscounts.pointsToEarn(RULE, new BigDecimal("100"))).isEqualTo(1);
        assertThat(BookingDiscounts.pointsToEarn(RULE, new BigDecimal("99"))).isEqualTo(0);
    }

    //ไม่มีกติกาที่เปิดใช้ หรือยอดที่จ่ายเป็น 0 → ไม่ได้แต้ม
    @Test
    void noPointsWithoutRuleOrPayment() {
        assertThat(BookingDiscounts.pointsToEarn(null, new BigDecimal("650"))).isEqualTo(0);
        assertThat(BookingDiscounts.pointsToEarn(RULE, BigDecimal.ZERO)).isEqualTo(0);
    }

    //แลก 100 แต้ม × 0.50 บาท → ส่วนลด 50 บาท
    @Test
    void pointsValueUsesPointValue() {
        assertThat(BookingDiscounts.pointsValue(RULE, 100)).isEqualByComparingTo("50");
    }
}
