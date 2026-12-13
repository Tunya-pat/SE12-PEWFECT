package com.example.project.promotion.support;

import java.math.BigDecimal;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * เกณฑ์ตรวจความเหมาะสมของโปรโมชั่น (application.properties → app.promotion-review.*)
 *
 * @param maxPercent      ส่วนลดแบบ % สูงสุดที่เหมาะสม
 * @param maxFixedRatio   ส่วนลดแบบบาท ต้องไม่เกินสัดส่วนนี้ของยอดขั้นต่ำ (0.5 = 50%)
 * @param maxDurationDays ระยะเวลาโปรโมชั่นที่เหมาะสม (วัน)
 * @param usageWarnRatio  เตือนเมื่อใช้สิทธิ์ไปแล้วเกินสัดส่วนนี้
 */
@ConfigurationProperties(prefix = "app.promotion-review")
public record PromotionReviewProperties(int maxPercent, BigDecimal maxFixedRatio, int maxDurationDays,
                                        BigDecimal usageWarnRatio) {
    /** ค่าเริ่มต้นเมื่อไม่ได้ตั้งไว้ (และใช้ในเทสต์) */
    public static PromotionReviewProperties defaults() {
        return new PromotionReviewProperties(50, new BigDecimal("0.5"), 90, new BigDecimal("0.9"));
    }
}
