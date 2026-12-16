package com.example.project.payment.event;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import com.example.project.payment.repository.PaymentRepository;
import com.example.project.payment.model.Payment;
import com.example.project.payment.service.PaymentRules;

/** ประกาศ PaymentConfirmedEvent ให้ระบบอื่น (ใช้ร่วมกันทั้งยืนยันอัตโนมัติและ admin ยืนยัน) */
@Component
public class PaymentEvents {
    private static final Logger log = LoggerFactory.getLogger(PaymentEvents.class);

    private final PaymentRepository payments;
    private final ApplicationEventPublisher publisher;

    public PaymentEvents(PaymentRepository payments, ApplicationEventPublisher publisher) {
        this.payments = payments;
        this.publisher = publisher;
    }

    /** เรียกหลังบันทึก CONFIRMED สำเร็จแล้ว — ถ้าฝั่งผู้รับพัง การยืนยันการชำระยังคงอยู่ */
    public void confirmed(Payment p) {
        try {
            boolean fullyPaid = PaymentRules.stage(payments.findByBookingIdOrderByCreatedAtAsc(p.getBookingId())) == PaymentRules.Stage.FULLY_PAID;
            publisher.publishEvent(new PaymentConfirmedEvent(p.getPaymentId(), p.getBookingId(), p.getCustomerId(), p.getShopId(),
                p.getPaymentType(), p.getAmount(), fullyPaid, p.getConfirmationSource(), p.getConfirmedAt()));
        } catch (RuntimeException e) {
            log.error("PaymentConfirmedEvent handler failed for payment {} (payment stays CONFIRMED)", p.getPaymentId(), e);
        }
    }
}
