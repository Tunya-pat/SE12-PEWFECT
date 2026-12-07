package com.example.project.external.booking;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * ข้อมูลการจองที่ S5 ต้องใช้ (อ่านอย่างเดียว) — มาจากระบบ Booking (S4) ของเพื่อน
 * status: PENDING_PAYMENT / CONFIRMED / COMPLETED / CANCELLED
 * customerPhone, petBreed: ใช้แสดงในหน้าร้านค้า (ต้องขอให้ S4 ส่งมาด้วย)
 */
public record BookingInfo(
    String bookingId,
    String customerId,
    String shopId,
    String customerName,
    String customerPhone,
    String petName,
    String petBreed,
    String serviceName,
    LocalDateTime appointmentAt,
    String status,
    BigDecimal totalPrice
) {
    public boolean isCancelled() { return "CANCELLED".equals(status); }
}
