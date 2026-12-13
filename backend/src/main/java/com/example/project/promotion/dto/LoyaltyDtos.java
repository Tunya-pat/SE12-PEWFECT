package com.example.project.promotion.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import com.example.project.promotion.model.LoyaltyRule;
import com.example.project.promotion.model.LoyaltyRuleStatus;
import com.example.project.promotion.model.TransactionType;

/** ข้อมูลรับ/ส่งของกติกาคะแนน (แอดมิน) และแต้มของลูกค้า */
public final class LoyaltyDtos {
    private LoyaltyDtos() {}

    public record LoyaltyRuleRequest(
            @Min(value = 1, message = "ยอดใช้จ่ายต้องเป็นจำนวนเต็มตั้งแต่ ฿1 ขึ้นไป")
            @Max(value = 100000, message = "ยอดใช้จ่ายต้องไม่เกิน ฿100,000")
            int spendingAmount,
            @Min(value = 1, message = "คะแนนที่ได้รับต้องเป็นจำนวนเต็มตั้งแต่ 1 ขึ้นไป")
            @Max(value = 1000, message = "คะแนนที่ได้รับต้องไม่เกิน 1,000")
            int pointsEarned,
            @NotNull(message = "กรุณากรอกมูลค่าของ 1 แต้ม")
            @DecimalMin(value = "0.01", message = "มูลค่าของ 1 แต้มต้องมากกว่า 0")
            @Digits(integer = 5, fraction = 2, message = "มูลค่าของ 1 แต้มมีทศนิยมได้ไม่เกิน 2 ตำแหน่ง")
            BigDecimal pointValue,
            @Min(value = 1, message = "แต้มขั้นต่ำที่ใช้ได้ต้องตั้งแต่ 1 ขึ้นไป")
            int minRedeemPoints,
            @Min(value = 1, message = "แต้มสูงสุดที่ใช้ได้ต้องตั้งแต่ 1 ขึ้นไป")
            int maxRedeemPoints,
            @NotNull(message = "กรุณาเลือกวันที่มีผลบังคับใช้")
            LocalDate effectiveDate,
            @NotNull(message = "กรุณาเลือกสถานะกติกา")
            LoyaltyRuleStatus status
    ) {}

    /** กติกา + จำนวนธุรกรรมแต้มที่อ้างอิงกติกานี้ */
    public record LoyaltyRuleView(LoyaltyRule rule, long earnCount, long redeemCount) {}

    public record PointHistory(String pointTransactionId, int points, TransactionType transactionType,
                               String bookingId, LocalDateTime createdAt) {}

    /** แต้มของลูกค้าที่ login อยู่ — rule = กติกาที่เปิดใช้งาน (null = ยังไม่มี) */
    public record MyPoints(String customerId, int pointsBalance, LoyaltyRule rule, List<PointHistory> history) {}
}
