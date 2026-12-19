package com.example.project.payment.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import com.example.project.payment.model.Payment;
import com.example.project.payment.model.PaymentType;
import com.example.project.payment.model.PaymentStatus;

/**
 * กฎการคำนวณยอดและลำดับงวด (ไม่แตะ database — ทดสอบได้ง่าย)
 *  งวดแรก: เลือก DEPOSIT (มัดจำ 50% ปัดขึ้นเป็นบาท) หรือ FULL (เต็มจำนวน)
 *  มัดจำยืนยันแล้ว → เหลืองวด BALANCE (ยอดสุทธิ − มัดจำที่ยืนยันแล้ว)
 *  FULL หรือ BALANCE ยืนยันแล้ว → ชำระครบ
 */
public final class PaymentRules {
    private PaymentRules() {}

    public enum Stage { AWAITING_FIRST_PAYMENT, AWAITING_BALANCE, FULLY_PAID }

    public static BigDecimal depositOf(BigDecimal net) {
        return net.divide(BigDecimal.valueOf(2), 0, RoundingMode.CEILING);
    }

    static boolean confirmed(List<Payment> payments, PaymentType type) {
        return payments.stream().anyMatch(p -> p.getPaymentType() == type && p.getStatus() == PaymentStatus.CONFIRMED);
    }

    public static BigDecimal paidAmount(List<Payment> payments) {
        return payments.stream().filter(p -> p.getStatus() == PaymentStatus.CONFIRMED)
            .map(Payment::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public static Stage stage(List<Payment> payments) {
        if (confirmed(payments, PaymentType.FULL) || confirmed(payments, PaymentType.BALANCE)) return Stage.FULLY_PAID;
        if (confirmed(payments, PaymentType.DEPOSIT)) return Stage.AWAITING_BALANCE;
        return Stage.AWAITING_FIRST_PAYMENT;
    }

    public static List<PaymentType> allowedTypes(List<Payment> payments) {
        return switch (stage(payments)) {
            case AWAITING_FIRST_PAYMENT -> List.of(PaymentType.DEPOSIT, PaymentType.FULL);
            case AWAITING_BALANCE -> List.of(PaymentType.BALANCE);
            case FULLY_PAID -> List.of();
        };
    }

    /** ยอดที่ต้องโอนสำหรับงวดประเภทนี้ (คำนวณฝั่ง server เสมอ ไม่เชื่อยอดจาก frontend) */
    public static BigDecimal amountFor(PaymentType type, BigDecimal net, List<Payment> payments) {
        return switch (type) {
            case DEPOSIT -> depositOf(net);
            case FULL -> net;
            case BALANCE -> net.subtract(paidAmount(payments)).max(BigDecimal.ZERO);
        };
    }
}
