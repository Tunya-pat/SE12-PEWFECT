package com.example.project.promotion.support;


import com.example.project.promotion.dto.CheckResult;
import com.example.project.promotion.dto.PromotionDtos.ReviewCheck;
import com.example.project.promotion.dto.ReviewVerdict;
import com.example.project.promotion.model.DiscountType;
import com.example.project.promotion.model.Promotion;
import com.example.project.promotion.model.PromotionStatus;
import com.example.project.external.catalog.CatalogShop;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static com.example.project.promotion.support.ThaiFormat.baht;
import static com.example.project.promotion.support.ThaiFormat.date;
import static com.example.project.promotion.support.ThaiFormat.number;
import static com.example.project.promotion.support.ThaiFormat.range;

/**
 * เกณฑ์ตรวจความเหมาะสมของโปรโมชั่นที่ร้านค้าสร้าง (หน้าแอดมิน: ตรวจสอบโปรโมชั่น)
 * ค่าเกณฑ์ตั้งได้ใน application.properties → app.promotion-review.*
 */
public final class PromotionReviewRules {

    private PromotionReviewRules() {}

    public static List<ReviewCheck> evaluate(Promotion p, CatalogShop shop, LocalDate today, PromotionReviewProperties cfg) {
        List<ReviewCheck> checks = new ArrayList<>();
        boolean percent = p.discountType() == DiscountType.PERCENT;
        String value = percent ? number(p.discountValue()) + "%" : baht(p.discountValue());

        // 1) มูลค่าส่วนลด
        if (percent) {
            boolean ok = p.discountValue().compareTo(BigDecimal.valueOf(cfg.maxPercent())) <= 0;
            checks.add(check("DISCOUNT_VALUE", "มูลค่าส่วนลด", "ไม่เกิน " + cfg.maxPercent() + "%", value,
                    ok ? CheckResult.PASS : CheckResult.FAIL,
                    ok ? null : "ส่วนลดสูงเกินไป อาจทำให้ร้านขาดทุน"));
        } else if (p.minSpend() <= 0) {
            checks.add(check("DISCOUNT_VALUE", "มูลค่าส่วนลด", fixedExpected(cfg), value + " (ไม่มียอดขั้นต่ำ)",
                    CheckResult.FAIL, "ลดเป็นจำนวนเงินแต่ไม่กำหนดยอดขั้นต่ำ ลูกค้าอาจได้ส่วนลดเกินราคาบริการ"));
        } else {
            BigDecimal ratio = p.discountValue().divide(BigDecimal.valueOf(p.minSpend()), 4, RoundingMode.HALF_UP);
            boolean ok = ratio.compareTo(cfg.maxFixedRatio()) <= 0;
            String pct = ratio.multiply(BigDecimal.valueOf(100)).setScale(0, RoundingMode.HALF_UP) + "%";
            checks.add(check("DISCOUNT_VALUE", "มูลค่าส่วนลด", fixedExpected(cfg),
                    value + " จากยอดขั้นต่ำ " + baht(p.minSpend()) + " (" + pct + ")",
                    ok ? CheckResult.PASS : CheckResult.FAIL,
                    ok ? null : "ส่วนลดคิดเป็นสัดส่วนสูงเมื่อเทียบกับยอดขั้นต่ำ"));
        }

        // 2) เพดานส่วนลด
        if (percent) {
            boolean ok = p.maxDiscount() != null;
            checks.add(check("MAX_DISCOUNT", "ส่วนลดสูงสุดต่อการจอง", "กำหนดเพดานส่วนลด (เมื่อลดเป็น %)",
                    ok ? baht(p.maxDiscount()) : "ไม่จำกัด", ok ? CheckResult.PASS : CheckResult.WARN,
                    ok ? null : "ยอดจองสูงจะได้ส่วนลดสูงตามไปด้วย ควรกำหนดส่วนลดสูงสุด"));
        } else {
            checks.add(check("MAX_DISCOUNT", "ส่วนลดสูงสุดต่อการจอง", "กำหนดเพดานส่วนลด (เมื่อลดเป็น %)",
                    "ไม่ต้องกำหนด (ลดเป็นจำนวนเงิน)", CheckResult.PASS, null));
        }

        // 3) ยอดใช้จ่ายขั้นต่ำ
        boolean hasMin = p.minSpend() > 0;
        checks.add(check("MIN_SPEND", "ยอดใช้จ่ายขั้นต่ำ", "มากกว่า ฿0", baht(p.minSpend()),
                hasMin ? CheckResult.PASS : CheckResult.WARN,
                hasMin ? null : "ไม่มียอดขั้นต่ำ ลูกค้าทุกรายได้ส่วนลด"));

        // 4) ระยะเวลา
        long days = ChronoUnit.DAYS.between(p.startDate(), p.endDate()) + 1;
        String period = range(p.startDate(), p.endDate()) + " (" + days + " วัน)";
        if (p.endDate().isBefore(p.startDate())) {
            checks.add(check("PERIOD", "ระยะเวลาโปรโมชั่น", "ไม่เกิน " + cfg.maxDurationDays() + " วัน",
                    date(p.startDate()) + " – " + date(p.endDate()), CheckResult.FAIL, "วันที่สิ้นสุดอยู่ก่อนวันที่เริ่มต้น"));
        } else {
            boolean ok = days <= cfg.maxDurationDays();
            checks.add(check("PERIOD", "ระยะเวลาโปรโมชั่น", "ไม่เกิน " + cfg.maxDurationDays() + " วัน", period,
                    ok ? CheckResult.PASS : CheckResult.WARN, ok ? null : "ระยะเวลานานเกินไป ควรแบ่งเป็นช่วง"));
        }

        // 5) สถานะเทียบกับวันหมดอายุ
        boolean expiredButActive = p.status() == PromotionStatus.ACTIVE && p.endDate().isBefore(today);
        checks.add(check("EXPIRY", "สถานะเทียบกับวันหมดอายุ", "หมดอายุแล้วต้องปิดใช้งาน",
                (p.status() == PromotionStatus.ACTIVE ? "เปิดใช้งาน" : "ปิดใช้งาน") + " • หมดเขต " + date(p.endDate()),
                expiredButActive ? CheckResult.WARN : CheckResult.PASS,
                expiredButActive ? "หมดอายุแล้วแต่ยังเปิดใช้งาน" : null));

        // 6) บริการที่เข้าร่วม
        Set<String> shopServiceIds = shop == null ? Set.of()
                : Set.copyOf(shop.serviceIds());
        List<String> unknown = p.eligibleServiceIds().stream().filter(id -> !shopServiceIds.contains(id)).toList();
        checks.add(check("SERVICES", "บริการที่เข้าร่วม", "เป็นบริการที่ร้านเปิดให้บริการ",
                p.eligibleServiceIds().size() + " บริการ", unknown.isEmpty() ? CheckResult.PASS : CheckResult.FAIL,
                unknown.isEmpty() ? null : "ไม่พบบริการ " + String.join(", ", unknown) + " ในร้าน"));

        // 7) จำนวนสิทธิ์
        if (p.usageLimit() == null) {
            checks.add(check("USAGE", "จำนวนสิทธิ์", "ยังมีสิทธิ์เหลือ",
                    "ใช้ไป " + p.usedCount() + " สิทธิ์ (ไม่จำกัด)", CheckResult.PASS, null));
        } else {
            BigDecimal used = BigDecimal.valueOf(p.usedCount())
                    .divide(BigDecimal.valueOf(p.usageLimit()), 4, RoundingMode.HALF_UP);
            boolean full = p.usedCount() >= p.usageLimit();
            boolean near = used.compareTo(cfg.usageWarnRatio()) >= 0;
            checks.add(check("USAGE", "จำนวนสิทธิ์", "ยังมีสิทธิ์เหลือ",
                    "ใช้ไป " + p.usedCount() + " / " + p.usageLimit() + " สิทธิ์",
                    full || near ? CheckResult.WARN : CheckResult.PASS,
                    full ? "สิทธิ์เต็มแล้ว ลูกค้าจะใช้โปรโมชั่นนี้ไม่ได้" : near ? "สิทธิ์ใกล้เต็ม" : null));
        }
        return checks;
    }

    public static ReviewVerdict verdictOf(List<ReviewCheck> checks) {
        if (checks.stream().anyMatch(c -> c.result() == CheckResult.FAIL)) return ReviewVerdict.NOT_SUITABLE;
        if (checks.stream().anyMatch(c -> c.result() == CheckResult.WARN)) return ReviewVerdict.REVIEW;
        return ReviewVerdict.SUITABLE;
    }

    private static String fixedExpected(PromotionReviewProperties cfg) {
        return "ไม่เกิน " + cfg.maxFixedRatio().multiply(BigDecimal.valueOf(100)).stripTrailingZeros().toPlainString()
                + "% ของยอดขั้นต่ำ";
    }

    private static ReviewCheck check(String key, String criterion, String expected, String actual,
                                     CheckResult result, String note) {
        return new ReviewCheck(key, criterion, expected, actual, result, note);
    }
}
