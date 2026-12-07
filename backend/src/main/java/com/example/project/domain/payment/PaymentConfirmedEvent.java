package com.example.project.domain.payment;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * ประกาศเมื่อการชำระงวดใดงวดหนึ่งได้รับการยืนยัน
 * ระบบอื่นรับไปทำต่อ: S4 อัปเดตสถานะการจอง, S6 เพิ่มแต้มเมื่อชำระครบ (fullyPaid)
 */
public record PaymentConfirmedEvent(
    String paymentId, String bookingId, String customerId, String shopId,
    PaymentType paymentType, BigDecimal amount, boolean fullyPaid, ConfirmationSource source, Instant confirmedAt
) {}
