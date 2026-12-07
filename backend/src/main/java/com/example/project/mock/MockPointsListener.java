package com.example.project.mock;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import com.example.project.domain.payment.PaymentConfirmedEvent;

/**
 * ⚠️ MOCK — แทนระบบแต้มสะสม (S6) ที่ต้องเพิ่มแต้มเมื่อการจองชำระครบ
 * ตอนทำ S6: สร้าง PointTransaction (EARN) ตาม PointsRule ที่มีผล โดยกันการให้แต้มซ้ำต่อ bookingId
 */
@Component
public class MockPointsListener {
    private static final Logger log = LoggerFactory.getLogger(MockPointsListener.class);

    @EventListener
    public void onPaymentConfirmed(PaymentConfirmedEvent e) {
        if (e.fullyPaid()) log.info("[MOCK S6] booking {} ชำระครบ → ควรเพิ่มแต้มให้ลูกค้า {}", e.bookingId(), e.customerId());
    }
}
