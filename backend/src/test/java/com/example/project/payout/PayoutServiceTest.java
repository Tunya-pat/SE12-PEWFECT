package com.example.project.payout;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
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
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.UpdateDefinition;
import com.mongodb.client.result.UpdateResult;

import com.example.project.admin.payout.dto.PayoutDtos.PayoutRow;
import com.example.project.admin.payout.dto.PayoutDtos.PrepareRequest;
import com.example.project.admin.payout.dto.PayoutDtos.PrepareResponse;
import com.example.project.admin.payout.model.ShopPayout;
import com.example.project.admin.payout.repository.ShopPayoutRepository;
import com.example.project.admin.payout.service.PayoutService;
import com.example.project.admin.payout.service.TransferProofStorage;
import com.example.project.admin.policy.model.PayoutSchedule;
import com.example.project.admin.policy.model.PlatformFeePolicy;
import com.example.project.admin.policy.service.FeePolicyService;
import com.example.project.admin.policy.service.PayoutScheduleService;
import com.example.project.external.auth.CurrentUser;
import com.example.project.external.auth.Role;
import com.example.project.external.shop.ShopGateway;
import com.example.project.external.shop.ShopInfo;
import com.example.project.payment.model.Payment;
import com.example.project.payment.model.PaymentProof;
import com.example.project.payment.model.PaymentType;
import com.example.project.payment.model.VerificationOutcome;
import com.example.project.payment.model.VerificationStatus;

/** S5 ShopPayout — แอดมินเตรียมยอดจ่ายร้าน: งวดที่ถูกจัดเข้ารอบอื่นไปแล้วต้องไม่ถูกจ่ายซ้ำ */
class PayoutServiceTest {
    private static final Instant NOW = Instant.parse("2026-12-19T03:00:00Z");
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 19);

    private MongoTemplate mongo;
    private ShopPayoutRepository payouts;
    private PayoutService service;
    private final CurrentUser admin = new CurrentUser("ADM-001", "แอดมิน", Set.of(Role.ADMIN), null);
    private final PrepareRequest lastWeek = new PrepareRequest(TODAY.minusDays(6), TODAY, null);

    /** งวดชำระของร้าน SHP-01 ที่ยืนยันแล้ว (ผ่านการตรวจสลิปอัตโนมัติ) */
    private static Payment confirmed(String id, String amount) {
        Payment p = Payment.create(id, "B-" + id, "CUS-001", "SHP-01", PaymentType.FULL, NOW);
        p.submitProof(new PaymentProof("PR-" + id, "/s", "F1", "image/png", NOW, null, null), new BigDecimal(amount), NOW);
        p.applyVerification("PR-" + id,
                new VerificationOutcome(VerificationStatus.VERIFIED, "MOCK", "REF-" + id, null, null, null), NOW);
        return p;
    }

    @BeforeEach
    void setUp() {
        mongo = mock(MongoTemplate.class);
        payouts = mock(ShopPayoutRepository.class);
        ShopGateway shops = mock(ShopGateway.class);
        FeePolicyService fees = mock(FeePolicyService.class);
        PayoutScheduleService schedules = mock(PayoutScheduleService.class);
        Clock clock = Clock.fixed(NOW, ZoneId.of("Asia/Bangkok"));
        service = new PayoutService(mongo, payouts, shops, fees, schedules, mock(TransferProofStorage.class), clock);

        // ค่าธรรมเนียม 10%, มีรอบโอนที่ใช้งานอยู่, ร้าน SHP-01 มีบัญชีธนาคาร
        PlatformFeePolicy policy = mock(PlatformFeePolicy.class);
        when(policy.getFeePolicyId()).thenReturn("FEE-1");
        when(policy.getFeeRate()).thenReturn(new BigDecimal("10"));
        when(fees.requireEffectiveAt(TODAY)).thenReturn(policy);

        PayoutSchedule schedule = mock(PayoutSchedule.class);
        when(schedule.getScheduleId()).thenReturn("SCH-1");
        when(schedules.requireActive()).thenReturn(schedule);

        when(shops.findById("SHP-01")).thenReturn(Optional.of(
                new ShopInfo("SHP-01", "Pawfect สุขุมวิท 39", "KBank", "012-3-45789-0", "บจก. ร้านตัวอย่าง")));
        when(payouts.insert(any(ShopPayout.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    /** งวดที่ยืนยันแล้วและยังไม่ได้จ่ายในช่วงที่เลือก */
    private void unpaid(Payment... list) {
        when(mongo.find(any(Query.class), eq(Payment.class))).thenReturn(List.of(list));
    }

    /** ผลการจองงวดเข้ารอบนี้ ตามลำดับงวด: 1 = จองสำเร็จ, 0 = ถูกจองไปแล้วโดยอีกคำขอ */
    private void claimResults(long first, long... rest) {
        UpdateResult[] more = new UpdateResult[rest.length];
        for (int i = 0; i < rest.length; i++) more[i] = UpdateResult.acknowledged(1, rest[i], null);
        when(mongo.updateFirst(any(Query.class), any(UpdateDefinition.class), eq(Payment.class)))
                .thenReturn(UpdateResult.acknowledged(1, first, null), more);
    }

    // งวดถูกจัดเข้ารอบอื่นไปแล้ว (จองไม่สำเร็จ) → ข้ามร้านนี้พร้อมเหตุผล และไม่สร้างรอบจ่ายซ้ำ
    @Test
    void alreadyClaimedPaymentIsNotPaidTwice() {
        unpaid(confirmed("P1", "1000"));
        claimResults(0);

        PrepareResponse result = service.prepare(admin, lastWeek);

        assertThat(result.created()).isEmpty();
        assertThat(result.skipped()).singleElement()
                .satisfies(s -> assertThat(s.reason()).contains("ถูกเตรียมไปแล้ว"));
        verify(payouts, never()).insert(any(ShopPayout.class));
    }

    // งวดยังไม่ถูกจัดเข้ารอบใด (จองสำเร็จ) → สร้างรอบจ่าย 1 รอบ ยอด 1,000 หักค่าธรรมเนียม 10% เหลือ 900
    @Test
    void unclaimedPaymentCreatesPayout() {
        unpaid(confirmed("P1", "1000"));
        claimResults(1);

        PrepareResponse result = service.prepare(admin, lastWeek);

        assertThat(result.skipped()).isEmpty();
        assertThat(result.created()).hasSize(1);
        PayoutRow row = result.created().get(0).summary();
        assertThat(row.grossAmount()).isEqualByComparingTo("1000");
        assertThat(row.feeAmount()).isEqualByComparingTo("100");
        assertThat(row.netAmount()).isEqualByComparingTo("900");
        verify(payouts).insert(any(ShopPayout.class));
    }

    // ร้านมี 2 งวด แต่งวดแรกถูกอีกคำขอจองไปก่อน → รอบนี้รวมเฉพาะงวดที่ 2 (500 บาท) ไม่นับงวดแรกซ้ำ
    @Test
    void partlyClaimedShopPaysOnlyRemainingPayments() {
        unpaid(confirmed("P1", "1000"), confirmed("P2", "500"));
        claimResults(0, 1);

        PrepareResponse result = service.prepare(admin, lastWeek);

        assertThat(result.created()).hasSize(1);
        PayoutRow row = result.created().get(0).summary();
        assertThat(row.itemCount()).isEqualTo(1);
        assertThat(row.grossAmount()).isEqualByComparingTo("500");
        assertThat(row.netAmount()).isEqualByComparingTo("450");
    }
}
