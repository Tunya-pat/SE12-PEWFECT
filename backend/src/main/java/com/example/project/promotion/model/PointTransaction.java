package com.example.project.promotion.model;

import java.time.LocalDateTime;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * ความเคลื่อนไหวของแต้ม (collection: point_transactions) — ต่อการจองมี EARN ได้ 1 และ REDEEM ได้ 1
 *
 * @param points    บวก = ได้รับ (EARN), ลบ = ใช้ไป (REDEEM)
 * @param bookingId การจองที่เกี่ยวข้อง (ยอดยกมามีค่าเป็น OPENING-BALANCE)
 * @param ruleId    กติกาที่ใช้คำนวณ (ทั้ง EARN และ REDEEM)
 */
@Document(collection = "point_transactions")
public record PointTransaction(
        @Id String pointTransactionId,
        int points,
        TransactionType transactionType,
        LocalDateTime createdAt,
        String loyaltyAccountId,
        String bookingId,
        String ruleId
) {}
