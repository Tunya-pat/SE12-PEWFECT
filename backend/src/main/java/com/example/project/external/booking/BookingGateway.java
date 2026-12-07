package com.example.project.external.booking;

import java.util.List;
import java.util.Optional;

/**
 * จุดเชื่อมกับระบบ Booking (S4) ของเพื่อน
 * ตอนนี้ใช้ MockBookingGateway — เมื่อของเพื่อนเสร็จ ให้ทำ implementation ใหม่
 * (เรียก service/repository ของ S4) แล้วปิด Mock ทิ้ง โค้ดฝั่ง Payment ไม่ต้องแก้
 */
public interface BookingGateway {
    Optional<BookingInfo> findById(String bookingId);

    /** การจองทั้งหมดของร้าน (ใช้ในหน้าติดตามการชำระเงินของร้านค้า) */
    List<BookingInfo> findByShopId(String shopId);

    /** การจองทั้งหมดของลูกค้า (ใช้ในหน้า "การจองของฉัน") */
    List<BookingInfo> findByCustomerId(String customerId);
}
