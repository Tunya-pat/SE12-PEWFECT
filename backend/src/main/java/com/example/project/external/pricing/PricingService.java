package com.example.project.external.pricing;

import java.math.BigDecimal;
import com.example.project.external.booking.BookingInfo;

/**
 * ยอดสุทธิของการจอง = ราคาบริการ − ส่วนลดโปรโมชั่น − ส่วนลดจากแต้ม
 * เป็นงานของระบบ S6 (โปรโมชั่นและแต้มสะสม) — ตอนนี้ใช้ MockPricingService
 * เมื่อทำ S6 แล้วให้ทำ implementation ใหม่ที่อ่าน PromotionUsage / PointTransaction ของการจองนั้น
 */
public interface PricingService {
    BigDecimal netAmount(BookingInfo booking);
}
