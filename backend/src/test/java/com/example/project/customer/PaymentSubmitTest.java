package com.example.project.customer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import com.example.project.customer.PaymentDtos.PaymentResponse;
import com.example.project.external.auth.CurrentUser;
import com.example.project.external.auth.Role;
import com.example.project.external.booking.BookingGateway;
import com.example.project.external.booking.BookingInfo;
import com.example.project.external.pricing.PricingService;
import com.example.project.external.shop.ShopGateway;
import com.example.project.payment.event.PaymentEvents;
import com.example.project.payment.model.PaymentStatus;
import com.example.project.payment.model.PaymentType;
import com.example.project.payment.model.VerificationOutcome;
import com.example.project.payment.model.VerificationStatus;
import com.example.project.payment.repository.PaymentRepository;
import com.example.project.payment.service.SlipChecker;
import com.example.project.payment.service.SlipReferenceRegistry;
import com.example.project.payment.service.SlipStorage;

/** S5 Payment — ลูกค้าส่งสลิป: สลิปที่เลขอ้างอิงเคยถูกใช้แล้วต้องไม่ถูกนับเป็นการชำระ */
class PaymentSubmitTest {
    private PaymentRepository payments;
    private BookingGateway bookings;
    private PricingService pricing;
    private SlipStorage slips;
    private SlipChecker checker;
    private SlipReferenceRegistry references;
    private PaymentEvents events;
    private PaymentService service;

    private final CurrentUser customer = new CurrentUser("CUS-001", "คุณพิมพ์ชนก", Set.of(Role.CUSTOMER), null);
    private final MockMultipartFile slip = new MockMultipartFile("file", "ok.png", "image/png", new byte[] {1, 2, 3});
    private final BookingInfo booking = new BookingInfo("B1", "CUS-001", "SHP-01", "คุณพิมพ์ชนก", "092-447-8810",
            "น้องไข่ต้ม", "ปอมเมอเรเนียน", "อาบน้ำ + ตัดขน", null, "PENDING_PAYMENT", new BigDecimal("650"));

    @BeforeEach
    void setUp() {
        payments = mock(PaymentRepository.class);
        bookings = mock(BookingGateway.class);
        pricing = mock(PricingService.class);
        slips = mock(SlipStorage.class);
        checker = mock(SlipChecker.class);
        references = mock(SlipReferenceRegistry.class);
        events = mock(PaymentEvents.class);
        Clock clock = Clock.fixed(Instant.parse("2026-12-19T03:00:00Z"), ZoneId.of("Asia/Bangkok"));
        service = new PaymentService(payments, bookings, pricing, slips, checker, references, events,
                mock(ShopGateway.class), clock);

        // การจอง B1 ยอด 650 ยังไม่เคยชำระ, สลิปผ่านการตรวจไฟล์และเก็บได้, ระบบตรวจสลิปบอกว่าถูกต้อง เลขอ้างอิง REF123
        when(bookings.findById("B1")).thenReturn(Optional.of(booking));
        when(pricing.netAmount(booking)).thenReturn(new BigDecimal("650"));
        when(slips.validate(slip)).thenReturn(new SlipStorage.SlipUpload(new byte[] {1, 2, 3}, "image/png", "ok.png"));
        when(slips.store(any(), anyString())).thenReturn(new SlipStorage.StoredSlip("F1", "image/png"));
        when(payments.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(checker.check(any(), any(), any(), any()))
                .thenReturn(new VerificationOutcome(VerificationStatus.VERIFIED, "MOCK", "REF123", null, null, null));
    }

    // สลิปถูกต้องแต่เลขอ้างอิงเคยถูกใช้แล้ว → REJECTED พร้อมเหตุผล "ซ้ำ" และไม่แจ้งระบบอื่นว่ายืนยันแล้ว
    @Test
    void duplicateSlipReferenceIsRejected() {
        when(references.claim(eq("REF123"), anyString(), anyString(), any())).thenReturn(false);

        PaymentResponse result = service.submitSlip(customer, "B1", PaymentType.DEPOSIT, slip, null, null);

        assertThat(result.status()).isEqualTo(PaymentStatus.REJECTED);
        assertThat(result.proofs().get(0).rejectionReason()).contains("ซ้ำ");
        verify(events, never()).confirmed(any());
    }

    // สลิปถูกต้องและเลขอ้างอิงใหม่ → CONFIRMED ยอดมัดจำ 325 (50% ของ 650) และแจ้งระบบอื่นว่ายืนยันแล้ว
    @Test
    void newSlipReferenceIsConfirmed() {
        when(references.claim(eq("REF123"), anyString(), anyString(), any())).thenReturn(true);

        PaymentResponse result = service.submitSlip(customer, "B1", PaymentType.DEPOSIT, slip, null, null);

        assertThat(result.status()).isEqualTo(PaymentStatus.CONFIRMED);
        assertThat(result.amount()).isEqualByComparingTo("325");
        verify(events).confirmed(any());
    }

    // ระบบตรวจสลิปบอกว่ายอดไม่ตรง → ไม่ต้องจองเลขอ้างอิงเลย (เลขนี้ยังใช้กับสลิปที่ถูกต้องได้ภายหลัง)
    @Test
    void mismatchedSlipDoesNotClaimReference() {
        when(checker.check(any(), any(), any(), any()))
                .thenReturn(new VerificationOutcome(VerificationStatus.MISMATCH, "MOCK", "REF123", null, null, "ยอดไม่ตรง"));

        PaymentResponse result = service.submitSlip(customer, "B1", PaymentType.DEPOSIT, slip, null, null);

        assertThat(result.status()).isEqualTo(PaymentStatus.REJECTED);
        verify(references, never()).claim(anyString(), anyString(), anyString(), any());
        verify(events, never()).confirmed(any());
    }
}
