package com.example.project.payment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import com.example.project.common.ApiException;
import com.example.project.payment.model.Payment;
import com.example.project.payment.model.PaymentType;
import com.example.project.payment.model.PaymentProof;
import com.example.project.payment.model.PaymentStatus;
import com.example.project.payment.service.PaymentRules;
import com.example.project.payment.service.SlipStorage;

class PaymentRulesTest {
    private static final Instant NOW = Instant.parse("2026-12-07T03:00:00Z");

    private static Payment payment(PaymentType type, String amount, PaymentStatus status) throws Exception {
        Payment p = Payment.create("P-" + type, "B1", "CUS-001", "SHP-01", type, NOW);
        set(p, "amount", new BigDecimal(amount));
        set(p, "status", status);
        return p;
    }

    private static void set(Object o, String field, Object value) throws Exception {
        Field f = o.getClass().getDeclaredField(field);
        f.setAccessible(true);
        f.set(o, value);
    }

    private static PaymentProof proof() {
        return new PaymentProof("PR1", "/slip", "F1", "image/png", NOW, null, null);
    }

    @Test
    void depositIsHalfRoundedUpToWholeBaht() {
        assertThat(PaymentRules.depositOf(new BigDecimal("801"))).isEqualByComparingTo("401");
        assertThat(PaymentRules.depositOf(new BigDecimal("590"))).isEqualByComparingTo("295");
        assertThat(PaymentRules.depositOf(new BigDecimal("800.50"))).isEqualByComparingTo("401");
    }

    @Test
    void firstPaymentCanBeDepositOrFull() {
        assertThat(PaymentRules.stage(List.of())).isEqualTo(PaymentRules.Stage.AWAITING_FIRST_PAYMENT);
        assertThat(PaymentRules.allowedTypes(List.of())).containsExactly(PaymentType.DEPOSIT, PaymentType.FULL);
        assertThat(PaymentRules.amountFor(PaymentType.FULL, new BigDecimal("801"), List.of())).isEqualByComparingTo("801");
    }

    @Test
    void depositConfirmedOnlyBalanceRemains() throws Exception {
        var list = List.of(payment(PaymentType.DEPOSIT, "401", PaymentStatus.CONFIRMED));
        assertThat(PaymentRules.stage(list)).isEqualTo(PaymentRules.Stage.AWAITING_BALANCE);
        assertThat(PaymentRules.allowedTypes(list)).containsExactly(PaymentType.BALANCE);
        assertThat(PaymentRules.amountFor(PaymentType.BALANCE, new BigDecimal("801"), list)).isEqualByComparingTo("400");
    }

    @Test
    void rejectedOrPendingDepositDoesNotCountAsPaid() throws Exception {
        var list = List.of(payment(PaymentType.DEPOSIT, "401", PaymentStatus.REJECTED),
                           payment(PaymentType.FULL, "801", PaymentStatus.PENDING));
        assertThat(PaymentRules.paidAmount(list)).isEqualByComparingTo("0");
        assertThat(PaymentRules.stage(list)).isEqualTo(PaymentRules.Stage.AWAITING_FIRST_PAYMENT);
    }

    @Test
    void fullOrBalanceConfirmedMeansFullyPaid() throws Exception {
        assertThat(PaymentRules.stage(List.of(payment(PaymentType.FULL, "801", PaymentStatus.CONFIRMED))))
            .isEqualTo(PaymentRules.Stage.FULLY_PAID);
        var both = List.of(payment(PaymentType.DEPOSIT, "401", PaymentStatus.CONFIRMED), payment(PaymentType.BALANCE, "400", PaymentStatus.CONFIRMED));
        assertThat(PaymentRules.stage(both)).isEqualTo(PaymentRules.Stage.FULLY_PAID);
        assertThat(PaymentRules.allowedTypes(both)).isEmpty();
        assertThat(PaymentRules.paidAmount(both)).isEqualByComparingTo("801");
    }

    @Test
    void resubmitAfterRejectIncrementsAttemptAndCannotSubmitWhilePending() throws Exception {
        Payment p = Payment.create("P1", "B1", "CUS-001", "SHP-01", PaymentType.DEPOSIT, NOW);
        p.submitProof(proof(), new BigDecimal("401"), NOW);
        assertThat(p.getStatus()).isEqualTo(PaymentStatus.PENDING);
        assertThat(p.getOpenBookingId()).isEqualTo("B1");
        assertThatThrownBy(() -> p.submitProof(proof(), new BigDecimal("401"), NOW)).isInstanceOf(ApiException.class);

        set(p, "status", PaymentStatus.REJECTED);
        p.submitProof(proof(), new BigDecimal("401"), NOW);
        assertThat(p.getProofs()).extracting(PaymentProof::getAttemptNo).containsExactly(1, 2);
    }

    @Test
    void detectsImageTypeFromFileContent() {
        assertThat(SlipStorage.detectContentType(new byte[]{(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A})).isEqualTo("image/png");
        assertThat(SlipStorage.detectContentType(new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 0x00})).isEqualTo("image/jpeg");
        assertThat(SlipStorage.detectContentType("%PDF-1.7".getBytes())).isNull();
    }
}
