package com.example.project.external.catalog;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * การจองเท่าที่ระบบโปรโมชั่นต้องใช้
 *
 * @param amount ราคาบริการก่อนส่วนลด
 * @param status PENDING_PAYMENT / CONFIRMED / COMPLETED / CANCELLED (เหมือน BookingInfo)
 */
public record CatalogBooking(
        String bookingId,
        String customerId,
        String shopId,
        String petName,
        List<String> serviceIds,
        BigDecimal amount,
        LocalDateTime appointmentAt,
        String status
) {
    public boolean isPendingPayment() { return "PENDING_PAYMENT".equals(status); }
    public boolean isCancelled() { return "CANCELLED".equals(status); }
}
