package com.example.project.external.booking;

/**
 * จุดเชื่อมกับระบบ Booking (S4) ของเพื่อน: การจองถูกยกเลิก (ลูกค้ายกเลิก หรือร้านปฏิเสธ)
 * ระบบจองเป็นผู้ประกาศ event นี้ — ระบบโปรโมชั่นรับไปคืนแต้มที่ใช้และคืนสิทธิ์โปรโมชั่น (BookingCancellationService)
 *
 * <p>ตอนนี้ใช้ MockBookingController จำลองการยกเลิก เมื่อต่อระบบจองจริง ให้ฝั่ง S4 เรียกหลังบันทึกสถานะ CANCELLED/REJECTED:
 * <pre>events.publishEvent(new BookingCancelledEvent(booking.id, booking.userId, reason));</pre>
 * (ApplicationEventPublisher ของ Spring) — โค้ดฝั่งโปรโมชั่นไม่ต้องแก้</p>
 *
 * @param customerId เจ้าของการจอง (null = ไม่ทราบ ให้ผู้รับหาเองจากการจอง)
 * @param reason     เหตุผลการยกเลิก (ถ้ามี)
 */
public record BookingCancelledEvent(String bookingId, String customerId, String reason) {}
