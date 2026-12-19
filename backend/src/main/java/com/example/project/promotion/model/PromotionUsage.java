package com.example.project.promotion.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

/**
 * การใช้โปรโมชั่นกับการจอง 1 ครั้ง (collection: promotion_usages) — 1 การจองมีได้ 1 รายการ
 * บันทึกตอนลูกค้าเลือกโปรโมชั่นในหน้าชำระเงิน เปลี่ยนได้จนกว่าจะส่งสลิปงวดแรก
 *
 * @param discountAmount ส่วนลดที่ลูกค้าได้รับจริง
 * @param releasedAt     เวลาที่คืนสิทธิ์เพราะการจองถูกยกเลิก (null = ยังใช้อยู่) — เก็บรายการไว้เป็นประวัติ
 *                       ยอดสุทธิของการจองนั้นจึงไม่เปลี่ยน แต่ไม่นับเป็นสิทธิ์ที่ใช้ไปแล้ว
 */
@Document(collection = "promotion_usages")
public record PromotionUsage(
        @Id String usageId,
        @Field(targetType = FieldType.DECIMAL128) BigDecimal discountAmount,
        LocalDateTime usedAt,
        String promotionId,
        String bookingId,
        String customerId,
        LocalDateTime releasedAt
) {
    public boolean isReleased() {
        return releasedAt != null;
    }

    public PromotionUsage released(LocalDateTime at) {
        return new PromotionUsage(usageId, discountAmount, usedAt, promotionId, bookingId, customerId, at);
    }
}
