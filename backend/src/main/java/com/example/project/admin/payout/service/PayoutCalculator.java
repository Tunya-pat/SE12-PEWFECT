package com.example.project.admin.payout.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import com.example.project.common.ApiException;

/** สูตรเงินของรอบจ่ายร้าน (ไม่มี I/O — ทดสอบได้ตรง ๆ) */
public final class PayoutCalculator {
    /** รอบหนึ่งยาวได้ไม่เกินนี้ (ครอบคลุมรอบรายเดือน) */
    public static final int MAX_PERIOD_DAYS = 31;

    private PayoutCalculator() {}

    /** ค่าธรรมเนียมของงวดเดียว = amount × rate% ปัดครึ่งขึ้นที่ 2 ตำแหน่ง (คิดรายงวดแล้วค่อยรวม ให้ตรงกับรายละเอียดที่ร้านเห็น) */
    public static BigDecimal feeOf(BigDecimal amount, BigDecimal ratePercent) {
        return amount.multiply(ratePercent).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
    }

    public static BigDecimal money(BigDecimal v) {
        return v.setScale(2, RoundingMode.HALF_UP);
    }

    /** ตรวจช่วงรอบ: เริ่ม ≤ สิ้นสุด, สิ้นสุดไม่เกินวันนี้, ยาวไม่เกิน 31 วัน */
    public static void validatePeriod(LocalDate start, LocalDate end, LocalDate today) {
        if (start == null || end == null) throw ApiException.badRequest("PERIOD_REQUIRED", "กรุณาระบุวันเริ่มและวันสิ้นสุดของรอบ");
        if (start.isAfter(end)) throw ApiException.badRequest("PERIOD_INVALID", "วันเริ่มต้องไม่อยู่หลังวันสิ้นสุด");
        if (end.isAfter(today)) throw ApiException.badRequest("PERIOD_IN_FUTURE", "วันสิ้นสุดของรอบต้องไม่เกินวันนี้");
        if (start.plusDays(MAX_PERIOD_DAYS - 1).isBefore(end)) {
            throw ApiException.badRequest("PERIOD_TOO_LONG", "รอบหนึ่งยาวได้ไม่เกิน " + MAX_PERIOD_DAYS + " วัน");
        }
    }
}
