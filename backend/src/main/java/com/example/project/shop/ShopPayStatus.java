package com.example.project.shop;

import com.example.project.domain.payment.Payment;

/**
 * สถานะที่ผู้แทนร้านค้าเห็น (ย่อจากสถานะของ S5)
 * PENDING = ยังไม่ได้ชำระ, PENDING_REVIEW = ส่งสลิปแล้ว รอตรวจ, CONFIRMED = ยืนยันแล้ว, REJECTED = สลิปไม่ผ่าน
 */
public enum ShopPayStatus {
    PENDING, PENDING_REVIEW, CONFIRMED, REJECTED;

    static ShopPayStatus of(Payment p) {
        if (p == null) return PENDING;
        return switch (p.getStatus()) {
            case PENDING, PENDING_REVIEW -> PENDING_REVIEW;   // PENDING ของ S5 = กำลังตรวจอัตโนมัติ
            case CONFIRMED -> CONFIRMED;
            case REJECTED -> REJECTED;
        };
    }
}
