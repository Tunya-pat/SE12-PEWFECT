package com.example.project.promotion.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import com.example.project.promotion.model.DiscountType;
import com.example.project.promotion.model.LoyaltyRule;

/** ข้อมูลรับ/ส่งของหน้าชำระเงินลูกค้า (เลือกโปรโมชั่นและใช้แต้มกับการจอง) */
public final class BookingPromoDtos {
    private BookingPromoDtos() {}

    public record BookingSummary(String bookingId, String shopName, String petName, List<String> serviceNames,
                                 LocalDateTime appointmentAt, BigDecimal basePrice, String status) {}

    /** โปรโมชั่นในหน้าชำระเงิน พร้อมผลว่าใช้กับการจองนี้ได้ไหม */
    public record BookingPromotion(
            String promotionId,
            String code,
            String promotionName,
            String description,
            DiscountType discountType,
            BigDecimal discountValue,
            int minSpend,
            Integer maxDiscount,
            List<String> serviceNames,
            LocalDate endDate,
            boolean eligible,
            String ineligibleReason,
            BigDecimal discountAmount
    ) {}

    /** โปรโมชั่นและแต้มที่ใช้กับการจองอยู่ตอนนี้ และยอดสุทธิ */
    public record AppliedDiscount(
            String promotionId,
            String code,
            BigDecimal promoDiscount,
            int pointsRedeemed,
            BigDecimal pointsDiscount,
            BigDecimal finalPrice,
            /** แต้มที่จะได้เมื่อชำระครบ (ตามกติกาที่เปิดใช้งานตอนนี้) */
            int pointsToEarn
    ) {}

    /**
     * @param pointsBalance แต้มคงเหลือ (ยังไม่รวมแต้มที่ใช้กับการจองนี้อยู่)
     * @param loyaltyRule   กติกาที่เปิดใช้งาน (null = สะสม/ใช้แต้มไม่ได้)
     * @param locked        true = เปลี่ยนโปรโมชั่น/แต้มไม่ได้แล้ว (ส่งสลิปแล้ว หรือการจองไม่ได้รอชำระ)
     */
    public record PromoBookingView(
            BookingSummary booking,
            List<BookingPromotion> availablePromos,
            int pointsBalance,
            LoyaltyRule loyaltyRule,
            AppliedDiscount applied,
            boolean locked,
            String lockedReason
    ) {}

    public record ValidateCodeRequest(@NotBlank(message = "กรุณากรอกโค้ดส่วนลด") String code) {}

    /** errorCode: NOT_FOUND | NOT_APPROVED | INACTIVE | EXPIRED | SERVICE_MISMATCH | MIN_SPEND_NOT_MET | USAGE_LIMIT */
    public record PromoValidationResult(boolean valid, BookingPromotion promo, BigDecimal discountAmount, String message,
                                        String errorCode) {}

    /** promotionId = null/ว่าง คือไม่ใช้โปรโมชั่น, pointsRedeemed = 0 คือไม่ใช้แต้ม */
    public record ApplyDiscountRequest(String promotionId,
                                       @Min(value = 0, message = "จำนวนแต้มต้องไม่ติดลบ") int pointsRedeemed) {}
}
