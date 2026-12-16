package com.example.project.promotion.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

/**
 * กติกาคะแนนสะสม (collection: loyalty_rules) — ใช้ทั้งตอนได้แต้มและตอนใช้แต้ม
 * สะสม: ทุก spendingAmount บาท ได้ pointsEarned แต้ม
 * ใช้แต้ม: 1 แต้ม = pointValue บาท ใช้ได้ครั้งละ minRedeemPoints – maxRedeemPoints แต้ม
 * ค่าในกติกาไม่ถูกแก้หลังบันทึก (เปลี่ยนได้แค่ status) ส่วนลดจากแต้มของการจองเก่าจึงคำนวณย้อนได้เสมอ
 */
@Document(collection = "loyalty_rules")
public record LoyaltyRule(
        @Id String ruleId,
        int spendingAmount,
        int pointsEarned,
        @Field(targetType = FieldType.DECIMAL128) BigDecimal pointValue,
        int minRedeemPoints,
        int maxRedeemPoints,
        LocalDate effectiveDate,
        String editedBy,
        LoyaltyRuleStatus status,
        LocalDateTime createdAt
) {
    public LoyaltyRule withStatus(LoyaltyRuleStatus newStatus) {
        return new LoyaltyRule(ruleId, spendingAmount, pointsEarned, pointValue, minRedeemPoints, maxRedeemPoints,
                effectiveDate, editedBy, newStatus, createdAt);
    }
}
