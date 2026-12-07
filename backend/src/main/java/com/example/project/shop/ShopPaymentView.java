package com.example.project.shop;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import com.example.project.domain.payment.Payment;
import com.example.project.domain.payment.PaymentRules;
import com.example.project.domain.payment.PaymentStatus;
import com.example.project.domain.payment.PaymentType;

/**
 * สรุปการชำระของการจอง 1 รายการ ในมุมของร้านค้า (ไม่มี I/O — ทดสอบได้ตรง ๆ)
 * แยกเป็น 2 งวดเสมอ: มัดจำ และ ยอดคงเหลือ — ถ้าลูกค้าจ่ายเต็มจำนวน (FULL) ทั้งสองงวดจะอ้างถึงรายการเดียวกัน
 */
public final class ShopPaymentView {
    private ShopPaymentView() {}

    public record Part(BigDecimal amount, ShopPayStatus status, boolean viaFull, Payment payment) {}

    public record Result(Part deposit, Part balance, ShopPayStatus overall, boolean partiallyPaid,
                         BigDecimal paidAmount, BigDecimal outstandingAmount, Instant lastConfirmedAt) {}

    private static Optional<Payment> latest(List<Payment> list, PaymentType type) {
        return list.stream().filter(p -> p.getPaymentType() == type).max(Comparator.comparing(Payment::getCreatedAt));
    }

    public static Result of(BigDecimal net, List<Payment> payments) {
        Payment full = latest(payments, PaymentType.FULL).orElse(null);
        Payment deposit = latest(payments, PaymentType.DEPOSIT).orElse(null);
        Payment balance = latest(payments, PaymentType.BALANCE).orElse(null);
        // ใช้ "เส้นทาง" ที่ลูกค้าเลือกล่าสุด: FULL หรือ DEPOSIT→BALANCE (เช่น FULL ถูกปฏิเสธแล้วเปลี่ยนไปจ่ายมัดจำ)
        boolean useFull = full != null && (deposit == null || full.getCreatedAt().isAfter(deposit.getCreatedAt()));

        BigDecimal depositAmount = deposit != null && !useFull && deposit.getAmount() != null ? deposit.getAmount() : PaymentRules.depositOf(net);
        BigDecimal balanceAmount = net.subtract(depositAmount).max(BigDecimal.ZERO);
        Part d, b;
        if (useFull) {
            ShopPayStatus s = ShopPayStatus.of(full);
            d = new Part(depositAmount, s, true, full);
            b = new Part(balanceAmount, s, true, full);
        } else {
            d = new Part(depositAmount, ShopPayStatus.of(deposit), false, deposit);
            b = new Part(balanceAmount, ShopPayStatus.of(balance), false, balance);
        }

        List<ShopPayStatus> both = List.of(d.status(), b.status());
        ShopPayStatus overall =
            both.stream().allMatch(s -> s == ShopPayStatus.CONFIRMED) ? ShopPayStatus.CONFIRMED
            : both.contains(ShopPayStatus.REJECTED) ? ShopPayStatus.REJECTED
            : both.contains(ShopPayStatus.PENDING_REVIEW) ? ShopPayStatus.PENDING_REVIEW
            : ShopPayStatus.PENDING;

        BigDecimal paid = PaymentRules.paidAmount(payments);
        Instant lastConfirmed = payments.stream().filter(p -> p.getStatus() == PaymentStatus.CONFIRMED)
            .map(Payment::getConfirmedAt).filter(Objects::nonNull).max(Comparator.naturalOrder()).orElse(null);
        return new Result(d, b, overall,
            d.status() == ShopPayStatus.CONFIRMED && b.status() != ShopPayStatus.CONFIRMED,
            paid, net.subtract(paid).max(BigDecimal.ZERO), lastConfirmed);
    }
}
