package com.example.project.promotion;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.example.project.external.booking.BookingGateway;
import com.example.project.external.booking.BookingInfo;
import com.example.project.payment.event.PaymentConfirmedEvent;
import com.example.project.payment.model.ConfirmationSource;
import com.example.project.payment.model.PaymentType;
import com.example.project.promotion.model.LoyaltyRule;
import com.example.project.promotion.model.LoyaltyRuleStatus;
import com.example.project.promotion.service.BookingDiscounts;
import com.example.project.promotion.service.LoyaltyRuleService;
import com.example.project.promotion.service.PointsEarningListener;
import com.example.project.promotion.service.PointsLedger;

/** S6 Loyalty Points — ให้แต้มเมื่อชำระครบเท่านั้น (ชำระแค่มัดจำยังไม่ได้แต้ม) */
class PointsEarningListenerTest {
    // ทุก 100 บาท ได้ 1 แต้ม
    private static final LoyaltyRule RULE = new LoyaltyRule("R1", 100, 1, new BigDecimal("0.50"), 10, 500,
            LocalDate.of(2026, 12, 1), "OWN-001", LoyaltyRuleStatus.ACTIVE, null);

    private BookingGateway bookings;
    private BookingDiscounts discounts;
    private LoyaltyRuleService ruleService;
    private PointsLedger ledger;
    private PointsEarningListener listener;

    @BeforeEach
    void setUp() {
        bookings = mock(BookingGateway.class);
        discounts = mock(BookingDiscounts.class);
        ruleService = mock(LoyaltyRuleService.class);
        ledger = mock(PointsLedger.class);
        listener = new PointsEarningListener(bookings, discounts, ruleService, ledger);
    }

    private static PaymentConfirmedEvent confirmed(PaymentType type, boolean fullyPaid) {
        return new PaymentConfirmedEvent("P1", "B1", "CUS-001", "SHP-01", type, new BigDecimal("325"),
                fullyPaid, ConfirmationSource.API, Instant.parse("2026-12-19T03:00:00Z"));
    }

    /** การจอง B1 ยอดสุทธิ 650 บาท */
    private void bookingNetIs(String amount) {
        BookingInfo info = mock(BookingInfo.class);
        when(bookings.findById("B1")).thenReturn(Optional.of(info));
        when(discounts.netAmount(info)).thenReturn(new BigDecimal(amount));
    }

    // จ่ายแค่มัดจำ (ยังไม่ครบ) → ไม่ให้แต้ม และไม่ต้องไปดูกติกาด้วย
    @Test
    void depositOnlyDoesNotEarnPoints() {
        listener.onPaymentConfirmed(confirmed(PaymentType.DEPOSIT, false));

        verifyNoInteractions(ledger);
        verifyNoInteractions(ruleService);
    }

    // จ่ายครบ (งวด BALANCE) ยอดสุทธิ 650 → ได้ 6 แต้มตามกติกาที่เปิดใช้
    @Test
    void fullyPaidEarnsPointsByActiveRule() {
        when(ruleService.activeRule()).thenReturn(Optional.of(RULE));
        bookingNetIs("650");

        listener.onPaymentConfirmed(confirmed(PaymentType.BALANCE, true));

        verify(ledger).earn("CUS-001", "B1", 6, "R1");
    }

    // จ่ายครบ แต่ยังไม่มีกติกาคะแนนที่เปิดใช้ → ไม่ให้แต้ม
    @Test
    void noActiveRuleMeansNoPoints() {
        when(ruleService.activeRule()).thenReturn(Optional.empty());

        listener.onPaymentConfirmed(confirmed(PaymentType.FULL, true));

        verify(ledger, never()).earn(anyString(), anyString(), anyInt(), any());
    }
}
