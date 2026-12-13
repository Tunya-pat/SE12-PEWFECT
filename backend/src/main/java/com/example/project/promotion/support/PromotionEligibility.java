package com.example.project.promotion.support;

import static com.example.project.promotion.support.ThaiFormat.baht;
import static com.example.project.promotion.support.ThaiFormat.range;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import com.example.project.external.catalog.CatalogBooking;
import com.example.project.promotion.model.ApprovalStatus;
import com.example.project.promotion.model.DiscountType;
import com.example.project.promotion.model.Promotion;
import com.example.project.promotion.model.PromotionStatus;

/** โปรโมชั่นใช้กับการจองได้หรือไม่ และส่วนลดที่ได้ (ไม่มี I/O — ทดสอบได้ตรง ๆ) */
public final class PromotionEligibility {
    /** เงื่อนไขที่ไม่ผ่าน: code ส่งให้ frontend, message แสดงให้ลูกค้า */
    public record Failure(String code, String message) {}

    private PromotionEligibility() {}

    /**
     * @param today        วันที่ลูกค้าเลือกใช้โปรโมชั่น (ต้องอยู่ในช่วงโปรโมชั่น)
     * @param serviceNames serviceId → ชื่อบริการ (ใช้แสดงข้อความ)
     * @return เงื่อนไขแรกที่ไม่ผ่าน (ว่าง = ใช้ได้)
     */
    public static Optional<Failure> firstFailure(Promotion p, CatalogBooking b, LocalDate today, Map<String, String> serviceNames) {
        if (p.approvalStatus() != ApprovalStatus.APPROVED) {
            return Optional.of(new Failure("NOT_APPROVED", "โปรโมชั่นนี้ยังไม่ผ่านการอนุมัติจากผู้ดูแลระบบ"));
        }
        if (p.status() != PromotionStatus.ACTIVE) {
            return Optional.of(new Failure("INACTIVE", "โปรโมชั่นนี้ปิดใช้งานอยู่"));
        }
        if (today.isBefore(p.startDate()) || today.isAfter(p.endDate())) {
            return Optional.of(new Failure("EXPIRED", "ใช้ได้เฉพาะ " + range(p.startDate(), p.endDate())));
        }
        if (b.serviceIds().stream().noneMatch(p.eligibleServiceIds()::contains)) {
            List<String> names = p.eligibleServiceIds().stream().map(id -> serviceNames.getOrDefault(id, id)).toList();
            return Optional.of(new Failure("SERVICE_MISMATCH", "ใช้ได้เฉพาะบริการ " + String.join(", ", names)));
        }
        BigDecimal shortBy = BigDecimal.valueOf(p.minSpend()).subtract(b.amount());
        if (shortBy.signum() > 0) {
            return Optional.of(new Failure("MIN_SPEND_NOT_MET",
                    "ยอดจองยังไม่ถึงขั้นต่ำ " + baht(p.minSpend()) + " (ขาดอีก " + baht(shortBy) + ")"));
        }
        if (p.usageLimit() != null && p.usedCount() >= p.usageLimit()) {
            return Optional.of(new Failure("USAGE_LIMIT", "สิทธิ์ของโปรโมชั่นนี้ถูกใช้ครบแล้ว"));
        }
        return Optional.empty();
    }

    /** ส่วนลดที่ได้จริง (ไม่เกินยอดจอง และไม่เกิน maxDiscount เมื่อเป็นแบบ %) */
    public static BigDecimal discountFor(Promotion p, BigDecimal amount) {
        BigDecimal base = Money.scale(amount);
        BigDecimal discount = p.discountType() == DiscountType.PERCENT
                ? base.multiply(p.discountValue()).divide(BigDecimal.valueOf(100))
                : p.discountValue();
        if (p.discountType() == DiscountType.PERCENT && p.maxDiscount() != null) {
            discount = Money.min(discount, Money.of(p.maxDiscount()));
        }
        return Money.scale(Money.min(discount, base));
    }
}
