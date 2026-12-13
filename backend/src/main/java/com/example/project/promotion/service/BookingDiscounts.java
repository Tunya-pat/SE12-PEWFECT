package com.example.project.promotion.service;

import java.math.BigDecimal;
import java.util.Optional;
import org.springframework.stereotype.Service;
import com.example.project.external.booking.BookingInfo;
import com.example.project.external.pricing.PricingService;
import com.example.project.promotion.model.LoyaltyRule;
import com.example.project.promotion.model.PointTransaction;
import com.example.project.promotion.model.Promotion;
import com.example.project.promotion.model.PromotionUsage;
import com.example.project.promotion.repository.LoyaltyRuleRepository;
import com.example.project.promotion.repository.PromotionRepository;
import com.example.project.promotion.repository.PromotionUsageRepository;
import com.example.project.promotion.support.Money;

/**
 * ส่วนลดที่ใช้กับการจอง และยอดสุทธิ = ราคาบริการ − ส่วนลดโปรโมชั่น − ส่วนลดจากแต้ม (ไม่ติดลบ)
 * เป็น PricingService ตัวจริงที่ระบบชำระเงิน (S5) ใช้คิดยอดมัดจำ/ยอดที่ต้องโอน
 */
@Service
public class BookingDiscounts implements PricingService {
    /** ส่วนลดของการจอง 1 รายการ — promotionId/code = null คือไม่ได้ใช้โปรโมชั่น */
    public record Discounts(String promotionId, String code, BigDecimal promoDiscount, int pointsRedeemed,
                            BigDecimal pointsDiscount, String ruleId) {
        public BigDecimal total() { return promoDiscount.add(pointsDiscount); }

        public BigDecimal netOf(BigDecimal price) {
            return Money.max(Money.ZERO, Money.scale(price).subtract(total()));
        }
    }

    private final PromotionUsageRepository usages;
    private final PromotionRepository promotions;
    private final LoyaltyRuleRepository rules;
    private final PointsLedger ledger;

    public BookingDiscounts(PromotionUsageRepository usages, PromotionRepository promotions, LoyaltyRuleRepository rules,
                            PointsLedger ledger) {
        this.usages = usages;
        this.promotions = promotions;
        this.rules = rules;
        this.ledger = ledger;
    }

    @Override
    public BigDecimal netAmount(BookingInfo booking) {
        return of(booking.bookingId()).netOf(booking.totalPrice());
    }

    public Discounts of(String bookingId) {
        Optional<PromotionUsage> usage = usages.findByBookingId(bookingId);
        String code = usage.flatMap(u -> promotions.findById(u.promotionId())).map(Promotion::code).orElse(null);
        Optional<PointTransaction> redeem = ledger.redeemOf(bookingId);
        int points = redeem.map(t -> -t.points()).orElse(0);
        String ruleId = redeem.map(PointTransaction::ruleId).orElse(null);
        BigDecimal pointsDiscount = redeem.flatMap(t -> rules.findById(t.ruleId()))
                .map(r -> pointsValue(r, points)).orElse(Money.ZERO);
        return new Discounts(usage.map(PromotionUsage::promotionId).orElse(null), code,
                usage.map(PromotionUsage::discountAmount).map(Money::scale).orElse(Money.ZERO),
                points, pointsDiscount, ruleId);
    }

    /** มูลค่าเป็นบาทของแต้ม ตามกติกาที่ใช้ตอนแลก */
    public static BigDecimal pointsValue(LoyaltyRule rule, int points) {
        return Money.scale(rule.pointValue().multiply(BigDecimal.valueOf(points)));
    }

    /** แต้มที่จะได้จากยอดที่ชำระ: ทุก spendingAmount บาท ได้ pointsEarned แต้ม (ปัดเศษทิ้ง) */
    public static int pointsToEarn(LoyaltyRule rule, BigDecimal paid) {
        if (rule == null || paid.signum() <= 0) return 0;
        return paid.divideToIntegralValue(BigDecimal.valueOf(rule.spendingAmount())).intValue() * rule.pointsEarned();
    }
}
