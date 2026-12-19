package com.example.project.portal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.project.account.model.User;
import com.example.project.account.service.AccountAccess;
import com.example.project.account.service.AccountService;
import com.example.project.admin.moderation.model.DisputeCase;
import com.example.project.admin.policy.service.FeePolicyService;
import com.example.project.booking.Booking;
import com.example.project.payment.model.PaymentStatus;
import com.example.project.portal.AdminPortalController.WithNote;
import com.example.project.portal.PortalService.BookingRow;
import com.example.project.portal.PortalService.PaymentRow;
import com.mongodb.client.result.UpdateResult;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import org.bson.Document;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.server.ResponseStatusException;

class AdminDisputeTest {
    private static final Instant NOW = Instant.parse("2026-12-07T03:00:00Z");
    private static final String CASE_ID = "case-1";
    private static final String BOOKING_ID = "booking-1";
    private final User admin = new User("admin-1", "admin@example.com", "", "test-hash", "Test Admin", "",
            List.of("admin"), "ACTIVE", "LOCAL", null, null, null, NOW, NOW);
    private final AccountAccess access = mock(AccountAccess.class);
    private final PortalService portal = mock(PortalService.class);
    private final MongoTemplate mongo = mock(MongoTemplate.class);
    private final AdminPortalController controller =
            new AdminPortalController(access, mock(AccountService.class), portal, mongo, mock(FeePolicyService.class));
    private final MockHttpServletRequest request = new MockHttpServletRequest();

    @BeforeEach
    void setUp() {
        when(access.requireAdmin(request)).thenReturn(admin);
    }

    // Admin TC-05 (U3) บันทึกคำตัดสินคืนเงินบางส่วน ปิดข้อพิพาท และเรียกบันทึก Audit Log
    @Test
    void tc05_partialRefundResolvesOpenDisputeAndRecordsDecision() {
        prepareRefund("OPEN");
        when(mongo.updateFirst(any(), any(), eq(DisputeCase.class))).thenReturn(UpdateResult.acknowledged(1, 1L, null));
        var amount = new BigDecimal("200.00");

        controller.decide(CASE_ID, new WithNote("PARTIAL_REFUND", " Evidence reviewed ", amount), request);

        var query = ArgumentCaptor.forClass(Query.class);
        var update = ArgumentCaptor.forClass(Update.class);
        verify(mongo).updateFirst(query.capture(), update.capture(), eq(DisputeCase.class));
        assertThat(query.getValue().getQueryObject()).containsEntry("id", CASE_ID).containsEntry("status", "OPEN");
        assertThat(update.getValue().getUpdateObject().get("$set", Document.class))
                .containsEntry("status", "RESOLVED")
                .containsEntry("decision", "PARTIAL_REFUND: Evidence reviewed")
                .containsEntry("refundAmount", amount)
                .containsEntry("handledBy", admin.id())
                .containsKey("resolvedAt");
        verify(portal).audit(admin, "PARTIAL_REFUND", "DISPUTE", CASE_ID);
    }

    // Admin TC-06 (U3) ยอดคืนเงินเกินยอดชำระที่ยืนยันแล้วต้องได้ 400 และไม่มีการบันทึกคำตัดสิน
    @Test
    void tc06_refundCannotExceedConfirmedPayments() {
        prepareRefund("OPEN");

        var error = assertThrows(ResponseStatusException.class, () -> controller.decide(CASE_ID,
                new WithNote("REFUND", "Evidence reviewed", new BigDecimal("500.01")), request));

        assertThat(error.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        verify(mongo, never()).updateFirst(any(), any(), eq(DisputeCase.class));
        verify(portal, never()).audit(any(), any(), any(), any());
    }

    // Admin TC-07 (U3) การตัดสินข้อพิพาทที่ปิดแล้วต้องได้ 409 และไม่มี Audit Log เพิ่ม
    @Test
    void tc07_resolvedDisputeCannotBeDecidedAgain() {
        when(portal.require(CASE_ID, DisputeCase.class)).thenReturn(dispute("RESOLVED"));
        when(mongo.updateFirst(any(), any(), eq(DisputeCase.class))).thenReturn(UpdateResult.acknowledged(0, 0L, null));

        var error = assertThrows(ResponseStatusException.class,
                () -> controller.decide(CASE_ID, new WithNote("REJECT", "Evidence reviewed", null), request));

        assertThat(error.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        verify(portal, never()).audit(any(), any(), any(), any());
    }

    private void prepareRefund(String status) {
        when(portal.require(CASE_ID, DisputeCase.class)).thenReturn(dispute(status));
        Booking booking = mock(Booking.class);
        when(portal.require(BOOKING_ID, Booking.class)).thenReturn(booking);
        var confirmed = new PaymentRow("payment-1", new BigDecimal("500.00"), PaymentStatus.CONFIRMED, NOW);
        var pending = new PaymentRow("payment-2", new BigDecimal("300.00"), PaymentStatus.PENDING, NOW);
        when(portal.bookingRow(booking)).thenReturn(new BookingRow(BOOKING_ID, "shop-1", "Test Shop",
                "Test Customer", "Test Pet", NOW, new BigDecimal("800.00"), "COMPLETED", List.of(confirmed, pending)));
    }

    private static DisputeCase dispute(String status) {
        return new DisputeCase(CASE_ID, "customer-1", "shop-1", BOOKING_ID, null, "Service dispute",
                List.of("evidence-1"), status, null, null, null, NOW, null);
    }
}
