package com.example.project.promotion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.example.project.common.ApiException;
import com.example.project.external.auth.CurrentUser;
import com.example.project.external.auth.Role;
import com.example.project.external.catalog.CatalogBooking;
import com.example.project.external.catalog.CatalogGateway;
import com.example.project.payment.repository.PaymentRepository;
import com.example.project.promotion.dto.BookingPromoDtos.ApplyDiscountRequest;
import com.example.project.promotion.model.LoyaltyRule;
import com.example.project.promotion.model.LoyaltyRuleStatus;
import com.example.project.promotion.repository.PointTransactionRepository;
import com.example.project.promotion.repository.PromotionRepository;
import com.example.project.promotion.repository.PromotionUsageRepository;
import com.example.project.promotion.service.BookingDiscounts;
import com.example.project.promotion.service.BookingDiscounts.Discounts;
import com.example.project.promotion.service.BookingPromoService;
import com.example.project.promotion.service.LoyaltyRuleService;
import com.example.project.promotion.service.PointsLedger;

/** S6 Loyalty Points — ลูกค้าใช้แต้มเป็นส่วนลด: แต้มไม่พอ / น้อยกว่าขั้นต่ำ / เกินสูงสุด / ส่วนลดเกินราคา ต้องถูกปฏิเสธ */
class BookingPromoServiceTest {
    // แลกได้ 10–500 แต้มต่อการจอง, 1 แต้ม = 0.50 บาท
    private static final LoyaltyRule RULE = new LoyaltyRule("R1", 100, 1, new BigDecimal("0.50"), 10, 500,
            LocalDate.of(2026, 12, 1), "OWN-001", LoyaltyRuleStatus.ACTIVE, null);
    private static final Discounts NONE =
            new Discounts(null, null, BigDecimal.ZERO, 0, BigDecimal.ZERO, null);

    private CatalogGateway catalog;
    private BookingDiscounts discounts;
    private PointsLedger ledger;
    private BookingPromoService service;
    private final CurrentUser customer = new CurrentUser("CUS-001", "คุณพิมพ์ชนก", Set.of(Role.CUSTOMER), null);

    @BeforeEach
    void setUp() {
        catalog = mock(CatalogGateway.class);
        discounts = mock(BookingDiscounts.class);
        ledger = mock(PointsLedger.class);
        LoyaltyRuleService ruleService = mock(LoyaltyRuleService.class);
        Clock clock = Clock.fixed(Instant.parse("2026-12-19T03:00:00Z"), ZoneId.of("Asia/Bangkok"));
        service = new BookingPromoService(catalog, mock(PromotionRepository.class), mock(PromotionUsageRepository.class),
                mock(PointTransactionRepository.class), mock(PaymentRepository.class), ruleService, ledger, discounts, clock);

        when(ruleService.activeRule()).thenReturn(Optional.of(RULE));
        bookingCosts("1000");
        when(discounts.of("B1")).thenReturn(NONE);
    }

    /** การจอง B1 ของ CUS-001 รอชำระเงิน ยอดตามที่กำหนด */
    private void bookingCosts(String amount) {
        when(catalog.findBooking("B1")).thenReturn(Optional.of(new CatalogBooking("B1", "CUS-001", "SHP-01",
                "น้องไข่ต้ม", List.of("svc-bath"), new BigDecimal(amount), null, "PENDING_PAYMENT")));
    }

    private void usePoints(int points) {
        service.apply(customer, "B1", new ApplyDiscountRequest(null, points));
    }

    /** ใช้แต้มแล้วต้องถูกปฏิเสธด้วยรหัสที่กำหนด และต้องไม่หักแต้ม */
    private void rejected(int points, String code) {
        assertThatThrownBy(() -> usePoints(points))
                .isInstanceOf(ApiException.class)
                .satisfies(e -> assertThat(((ApiException) e).getCode()).isEqualTo(code));
        verify(ledger, never()).redeem(anyString(), anyString(), anyInt(), anyString());
    }

    // มี 50 แต้ม ขอใช้ 100 แต้ม → แต้มไม่พอ (POINTS_INSUFFICIENT) และไม่หักแต้ม
    @Test
    void notEnoughPointsIsRejected() {
        when(ledger.balance("CUS-001")).thenReturn(50);

        rejected(100, "POINTS_INSUFFICIENT");
    }

    // มี 100 แต้มพอดี ขอใช้ 100 แต้ม → ใช้ได้ และหักแต้ม 100
    @Test
    void exactlyEnoughPointsCanBeUsed() {
        when(ledger.balance("CUS-001")).thenReturn(100);

        usePoints(100);

        verify(ledger).redeem("CUS-001", "B1", 100, "R1");
    }

    // คงเหลือ 50 แต่เคยใช้กับการจองนี้อยู่แล้ว 60 → ใช้ได้รวม 110 จึงเปลี่ยนเป็น 100 แต้มได้
    @Test
    void pointsAlreadyUsedOnThisBookingCountAsAvailable() {
        when(ledger.balance("CUS-001")).thenReturn(50);
        when(discounts.of("B1")).thenReturn(new Discounts(null, null, BigDecimal.ZERO, 60, new BigDecimal("30"), "R1"));

        usePoints(100);

        verify(ledger).redeem("CUS-001", "B1", 100, "R1");
    }

    // ใช้ 5 แต้ม (ขั้นต่ำ 10) → POINTS_BELOW_MIN / ใช้ 600 แต้ม (สูงสุด 500) → POINTS_ABOVE_MAX
    @Test
    void pointsOutsideRuleLimitsAreRejected() {
        when(ledger.balance("CUS-001")).thenReturn(1000);

        rejected(5, "POINTS_BELOW_MIN");
        rejected(600, "POINTS_ABOVE_MAX");
    }

    // การจอง 100 บาท ใช้ 300 แต้ม (= 150 บาท) → ส่วนลดเกินยอดที่ต้องชำระ (POINTS_EXCEED_PRICE)
    @Test
    void pointsDiscountCannotExceedPrice() {
        bookingCosts("100");
        when(ledger.balance("CUS-001")).thenReturn(300);

        rejected(300, "POINTS_EXCEED_PRICE");
    }
}
