package com.example.project.promotion.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;
import com.fasterxml.jackson.annotation.JsonIgnore;

/**
 * โปรโมชั่นที่ร้านค้าสร้าง (collection: promotions)
 *
 * @param eligibleServiceIds รหัสบริการที่เข้าร่วม (อ้างอิงบริการของร้านจาก CatalogGateway)
 * @param maxDiscount        ส่วนลดสูงสุดเมื่อเป็นแบบ % (null = ไม่จำกัด)
 * @param usageLimit         จำนวนสิทธิ์ทั้งหมด (null = ไม่จำกัด)
 * @param usedCount          จำนวนครั้งที่ถูกใช้ (= จำนวน PromotionUsage ของโปรโมชั่นนี้)
 * @param approvalStatus     ผลการตรวจ — ลูกค้าใช้ได้เฉพาะโปรโมชั่นที่ APPROVED และ ACTIVE
 * @param reviewNote         ความเห็นล่าสุดของแอดมิน (เช่น เหตุผลที่ไม่อนุมัติ)
 * @param reviewedBy         ผู้ตรวจล่าสุด (null = ยังไม่ถูกตรวจ)
 * @param reviewHistory      ประวัติการส่งตรวจ/ผลการตรวจ เรียงจากเก่าไปใหม่
 */
@Document(collection = "promotions")
public record Promotion(
        @Id String promotionId,
        String code,
        String promotionName,
        String description,
        DiscountType discountType,
        @Field(targetType = FieldType.DECIMAL128) BigDecimal discountValue,
        int minSpend,
        Integer maxDiscount,
        List<String> eligibleServiceIds,
        LocalDate startDate,
        LocalDate endDate,
        PromotionStatus status,
        Integer usageLimit,
        int usedCount,
        String shopId,
        ApprovalStatus approvalStatus,
        String reviewNote,
        String reviewedBy,
        LocalDateTime reviewedAt,
        List<ReviewLog> reviewHistory
) {
    public Promotion {
        if (approvalStatus == null) approvalStatus = ApprovalStatus.PENDING;
        eligibleServiceIds = eligibleServiceIds == null ? List.of() : List.copyOf(eligibleServiceIds);
        reviewHistory = reviewHistory == null ? List.of() : List.copyOf(reviewHistory);
    }

    /** โค้ดเก็บเป็นตัวพิมพ์ใหญ่ไม่มีช่องว่าง — ใช้ทั้งตอนบันทึกและตอนค้น */
    public static String normalizeCode(String code) {
        return code == null ? "" : code.trim().toUpperCase(java.util.Locale.ROOT);
    }

    /** ลูกค้าเห็นและใช้ได้ = อนุมัติแล้ว และร้านเปิดใช้งาน */
    @JsonIgnore
    public boolean isLive() {
        return approvalStatus == ApprovalStatus.APPROVED && status == PromotionStatus.ACTIVE;
    }

    public Promotion withStatus(PromotionStatus newStatus) {
        return new Promotion(promotionId, code, promotionName, description, discountType, discountValue, minSpend,
                maxDiscount, eligibleServiceIds, startDate, endDate, newStatus, usageLimit, usedCount, shopId,
                approvalStatus, reviewNote, reviewedBy, reviewedAt, reviewHistory);
    }

    public Promotion withUsedCount(int count) {
        return new Promotion(promotionId, code, promotionName, description, discountType, discountValue, minSpend,
                maxDiscount, eligibleServiceIds, startDate, endDate, status, usageLimit, Math.max(0, count), shopId,
                approvalStatus, reviewNote, reviewedBy, reviewedAt, reviewHistory);
    }

    /** ร้านส่งตรวจ (ใหม่) — กลับไปรอตรวจ และล้างผลตรวจครั้งก่อน */
    public Promotion submittedForReview(ReviewLog log) {
        return new Promotion(promotionId, code, promotionName, description, discountType, discountValue, minSpend,
                maxDiscount, eligibleServiceIds, startDate, endDate, status, usageLimit, usedCount, shopId,
                ApprovalStatus.PENDING, null, null, null, append(log));
    }

    /** บันทึกผลตรวจ (ระบบหรือแอดมิน) */
    public Promotion reviewed(ApprovalStatus result, ReviewLog log) {
        return new Promotion(promotionId, code, promotionName, description, discountType, discountValue, minSpend,
                maxDiscount, eligibleServiceIds, startDate, endDate, status, usageLimit, usedCount, shopId,
                result, log.note(), log.by(), log.at(), append(log));
    }

    private List<ReviewLog> append(ReviewLog log) {
        List<ReviewLog> list = new ArrayList<>(reviewHistory);
        list.add(log);
        return list;
    }
}
