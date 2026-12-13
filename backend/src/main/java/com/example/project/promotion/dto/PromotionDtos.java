package com.example.project.promotion.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import com.example.project.external.catalog.CatalogService;
import com.example.project.promotion.model.ApprovalStatus;
import com.example.project.promotion.model.DiscountType;
import com.example.project.promotion.model.Promotion;
import com.example.project.promotion.model.PromotionStatus;

/** ข้อมูลรับ/ส่งของหน้าร้านค้า (จัดการโปรโมชั่น) และหน้าแอดมิน (ตรวจสอบโปรโมชั่น) */
public final class PromotionDtos {
    private PromotionDtos() {}

    // ---------- ร้านค้า ----------

    /** ร้านและบริการของร้าน (ใช้เลือกบริการที่เข้าร่วมโปรโมชั่น) */
    public record ShopServices(String shopId, String shopName, List<CatalogService> services) {}

    public record PromotionRequest(
            @Pattern(regexp = "^[A-Za-z0-9]{0,20}$", message = "โค้ดส่วนลดใช้ได้เฉพาะ A-Z และ 0-9 ไม่เกิน 20 ตัว")
            String code,
            @NotBlank(message = "กรุณากรอกชื่อโปรโมชั่น")
            @Size(max = 100, message = "ชื่อโปรโมชั่นยาวเกิน 100 ตัวอักษร")
            String promotionName,
            @Size(max = 500, message = "คำอธิบายยาวเกิน 500 ตัวอักษร")
            String description,
            @NotNull(message = "กรุณาเลือกประเภทส่วนลด")
            DiscountType discountType,
            @NotNull(message = "กรุณากรอกมูลค่าส่วนลด")
            @DecimalMin(value = "0.01", message = "มูลค่าส่วนลดต้องมากกว่า 0")
            @Digits(integer = 7, fraction = 2, message = "มูลค่าส่วนลดมีทศนิยมได้ไม่เกิน 2 ตำแหน่ง")
            BigDecimal discountValue,
            @Min(value = 0, message = "ยอดใช้จ่ายขั้นต่ำต้องไม่ติดลบ")
            int minSpend,
            @Min(value = 1, message = "ส่วนลดสูงสุดต้องมากกว่า 0")
            Integer maxDiscount,
            @NotEmpty(message = "กรุณาเลือกบริการที่เข้าร่วมอย่างน้อย 1 รายการ")
            List<String> eligibleServiceIds,
            @NotNull(message = "กรุณาเลือกวันที่เริ่มต้น")
            LocalDate startDate,
            @NotNull(message = "กรุณาเลือกวันที่สิ้นสุด")
            LocalDate endDate,
            @NotNull(message = "กรุณาเลือกสถานะ")
            PromotionStatus status,
            @Min(value = 1, message = "จำนวนสิทธิ์ต้องมากกว่า 0")
            Integer usageLimit
    ) {}

    public record StatusUpdateRequest(@NotNull(message = "กรุณาระบุสถานะ") PromotionStatus status) {}

    /** ผลตรวจเบื้องต้นก่อนบันทึก — autoApprove = บันทึกแล้วระบบอนุมัติให้ทันที */
    public record PromotionPrecheck(ReviewVerdict verdict, List<ReviewCheck> checks, boolean autoApprove, String message) {}

    // ---------- แอดมิน ----------

    /**
     * ผลตรวจ 1 เกณฑ์
     *
     * @param key DISCOUNT_VALUE | MAX_DISCOUNT | MIN_SPEND | PERIOD | EXPIRY | SERVICES | USAGE
     */
    public record ReviewCheck(String key, String criterion, String expected, String actual, CheckResult result, String note) {}

    /** releasedAt = คืนสิทธิ์แล้วเพราะการจองถูกยกเลิก (null = ยังนับเป็นสิทธิ์ที่ใช้ไป) */
    public record UsageRecord(String usageId, String bookingId, String customerName, BigDecimal discountAmount,
                              LocalDateTime usedAt, LocalDateTime releasedAt) {}

    public record PromotionReviewResponse(
            Promotion promotion,
            String shopName,
            List<String> serviceNames,
            ReviewVerdict verdict,
            List<ReviewCheck> checks,
            int usageCount,
            BigDecimal totalDiscount,
            List<UsageRecord> usages
    ) {}

    /** decision = APPROVED หรือ REJECTED, note บังคับเมื่อไม่อนุมัติ (ร้านค้าเห็นข้อความนี้) */
    public record ReviewDecisionRequest(
            @NotNull(message = "กรุณาเลือกผลการตรวจ") ApprovalStatus decision,
            @Size(max = 500, message = "ความเห็นยาวเกิน 500 ตัวอักษร") String note
    ) {}
}
