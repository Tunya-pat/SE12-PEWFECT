package com.example.project.mock;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import com.example.project.domain.payment.PaymentConfirmedEvent;

/**
 * ⚠️ MOCK — แทนฝั่ง Booking (S4) ที่ต้องอัปเดตสถานะการจองเมื่อชำระเงินแล้ว
 * ตอนต่อของจริง: ให้ S4 รับ event นี้ (หรือเรียก service ของ S4) เพื่อเปลี่ยน Booking.status
 */
@Component
public class MockBookingPaymentListener {
    private static final Logger log = LoggerFactory.getLogger(MockBookingPaymentListener.class);

    @EventListener
    public void onPaymentConfirmed(PaymentConfirmedEvent e) {
        log.info("[MOCK S4] booking {} ← ชำระ {} ฿{} แล้ว{} → ควรเปลี่ยนสถานะการจองเป็น CONFIRMED",
            e.bookingId(), e.paymentType(), e.amount(), e.fullyPaid() ? " (ครบ)" : " (ยังเหลือยอดคงเหลือ)");
    }
}
