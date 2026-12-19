package com.example.project.promotion.service;

import java.math.BigDecimal;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import com.example.project.external.booking.BookingGateway;
import com.example.project.payment.event.PaymentConfirmedEvent;
import com.example.project.promotion.model.LoyaltyRule;

/**
 * ให้แต้มเมื่อการจองชำระครบ (PaymentConfirmedEvent.fullyPaid) ตามกติกาที่เปิดใช้งานตอนนั้น
 * คิดจากยอดสุทธิที่ลูกค้าจ่ายจริง (หลังหักโปรโมชั่นและแต้ม) — ต่อการจองให้ได้ครั้งเดียว
 */
@Component
public class PointsEarningListener {
    private static final Logger log = LoggerFactory.getLogger(PointsEarningListener.class);

    private final BookingGateway bookings;
    private final BookingDiscounts discounts;
    private final LoyaltyRuleService ruleService;
    private final PointsLedger ledger;

    public PointsEarningListener(BookingGateway bookings, BookingDiscounts discounts, LoyaltyRuleService ruleService,
                                 PointsLedger ledger) {
        this.bookings = bookings;
        this.discounts = discounts;
        this.ruleService = ruleService;
        this.ledger = ledger;
    }

    @EventListener
    public void onPaymentConfirmed(PaymentConfirmedEvent e) {
        if (!e.fullyPaid()) return;
        LoyaltyRule rule = ruleService.activeRule().orElse(null);
        if (rule == null) {
            log.info("Booking {} fully paid but no active loyalty rule — no points earned", e.bookingId());
            return;
        }
        BigDecimal paid = bookings.findById(e.bookingId()).map(discounts::netAmount).orElse(null);
        if (paid == null) {
            log.warn("Booking {} fully paid but not found — no points earned", e.bookingId());
            return;
        }
        int points = BookingDiscounts.pointsToEarn(rule, paid);
        if (ledger.earn(e.customerId(), e.bookingId(), points, rule.ruleId())) {
            log.info("Booking {} fully paid → customer {} earned {} points (rule {})", e.bookingId(), e.customerId(), points, rule.ruleId());
        }
    }
}
