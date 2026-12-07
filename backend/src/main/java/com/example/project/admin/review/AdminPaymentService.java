package com.example.project.admin.review;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;
import com.example.project.admin.review.AdminPaymentDtos.*;
import com.example.project.common.ApiException;
import com.example.project.external.booking.BookingGateway;
import com.example.project.external.booking.BookingInfo;
import com.example.project.domain.payment.ConfirmationSource;
import com.example.project.external.auth.CurrentUser;
import com.example.project.domain.payment.Payment;
import com.example.project.domain.payment.PaymentEvents;
import com.example.project.domain.payment.PaymentProof;
import com.example.project.domain.payment.PaymentRepository;
import com.example.project.domain.payment.PaymentStatus;
import com.example.project.domain.payment.PaymentType;
import com.example.project.external.pricing.PricingService;
import com.example.project.external.auth.Role;
import com.example.project.domain.payment.SlipReferenceRegistry;
import com.example.project.domain.payment.VerificationStatus;

/** งานของผู้ดูแลระบบ: ดูรายการชำระทั้งหมด และตัดสินสลิปที่ตรวจอัตโนมัติไม่ได้ */
@Service
public class AdminPaymentService {
    private static final int MAX_PAGE_SIZE = 100;

    private final PaymentRepository payments;
    private final MongoTemplate mongo;
    private final BookingGateway bookings;
    private final PricingService pricing;
    private final SlipReferenceRegistry references;
    private final PaymentEvents events;
    private final Clock clock;

    public AdminPaymentService(PaymentRepository payments, MongoTemplate mongo, BookingGateway bookings, PricingService pricing,
                               SlipReferenceRegistry references, PaymentEvents events, Clock clock) {
        this.payments = payments;
        this.mongo = mongo;
        this.bookings = bookings;
        this.pricing = pricing;
        this.references = references;
        this.events = events;
        this.clock = clock;
    }

    // ---------- อ่าน ----------

    /**
     * รายการชำระเงิน (สลิปที่ส่งล่าสุดก่อน) กรองตามสถานะ/ประเภท และค้นหาจากรหัสรายการ รหัสการจอง หรือชื่อลูกค้า
     * หมายเหตุ: ชื่อลูกค้ามาจากระบบ Booking จึงค้นหาในหน่วยความจำ — ถ้าข้อมูลเยอะมากควรเก็บชื่อไว้ใน Payment แทน
     */
    public PageResponse<AdminPaymentRow> list(CurrentUser user, PaymentStatus status, PaymentType type, String q, int page, int size) {
        user.require(Role.ADMIN, Role.OWNER);
        int pageSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        int pageNo = Math.max(page, 0);
        Criteria c = new Criteria();
        if (status != null) c = c.and("status").is(status);
        if (type != null) c = c.and("paymentType").is(type);
        String needle = q == null ? "" : q.trim().toLowerCase(Locale.ROOT);
        List<AdminPaymentRow> rows = mongo.find(new Query(c), Payment.class).stream()
            .map(this::toRow)
            .filter(r -> needle.isEmpty() || (r.paymentId() + " " + r.bookingId() + " " + r.customerName()).toLowerCase(Locale.ROOT).contains(needle))
            .sorted(Comparator.comparing(AdminPaymentRow::latestSubmittedAt, Comparator.nullsLast(Comparator.reverseOrder())))
            .toList();
        int from = Math.min(pageNo * pageSize, rows.size());
        return new PageResponse<>(rows.subList(from, Math.min(from + pageSize, rows.size())), pageNo, pageSize, rows.size());
    }

    public AdminPaymentDetail detail(CurrentUser user, String paymentId) {
        user.require(Role.ADMIN, Role.OWNER);
        return toDetail(find(paymentId));
    }

    public ReviewStats stats(CurrentUser user) {
        user.require(Role.ADMIN, Role.OWNER);
        Instant startOfToday = LocalDate.now(clock).atStartOfDay(clock.getZone()).toInstant();
        long pending = mongo.count(Query.query(Criteria.where("status").in(PaymentStatus.PENDING_REVIEW, PaymentStatus.PENDING)), Payment.class);
        List<Payment> notConfirmed = mongo.find(Query.query(Criteria.where("status").ne(PaymentStatus.CONFIRMED)), Payment.class);
        long problems = notConfirmed.stream().map(Payment::latestProof)
            .filter(p -> p != null && (p.getVerificationStatus() == VerificationStatus.MISMATCH || p.getVerificationStatus() == VerificationStatus.INCONCLUSIVE))
            .count();
        long reviewedToday = mongo.find(Query.query(new Criteria().orOperator(
                Criteria.where("proofs.reviewedAt").gte(startOfToday), Criteria.where("proofs.verifiedAt").gte(startOfToday))), Payment.class)
            .stream().flatMap(p -> p.getProofs().stream())
            .filter(p -> isAfter(p.getReviewedAt(), startOfToday) || isAfter(p.getVerifiedAt(), startOfToday))
            .count();
        long confirmedByAdmin = mongo.count(Query.query(Criteria.where("confirmationSource").is(ConfirmationSource.ADMIN)
            .and("confirmedAt").gte(startOfToday)), Payment.class);
        return new ReviewStats(pending, problems, reviewedToday, confirmedByAdmin);
    }

    private static boolean isAfter(Instant t, Instant from) {
        return t != null && !t.isBefore(from);
    }

    // ---------- ตัดสิน ----------

    public AdminPaymentDetail confirm(CurrentUser user, String paymentId, ConfirmRequest req) {
        CurrentUser admin = user.require(Role.ADMIN);
        Payment p = find(paymentId);
        if (!p.isAwaitingAdmin()) throw ApiException.conflict("NOT_AWAITING_REVIEW", "รายการนี้ไม่อยู่ในสถานะรอตรวจสอบ (สถานะปัจจุบัน: " + p.getStatus() + ")");

        // ถ้าตัวตรวจสลิปอ่านเลขอ้างอิงได้ ต้องไม่ซ้ำกับสลิปที่ยืนยันไปแล้ว
        String ref = p.latestProof().getTransactionReference();
        boolean claimed = false;
        if (ref != null && !ref.isBlank()) {
            claimed = references.claim(ref, p.getPaymentId(), p.latestProof().getProofId(), Instant.now(clock));
            if (!claimed) throw ApiException.conflict("DUPLICATE_SLIP", "เลขอ้างอิงในสลิปนี้ถูกใช้ยืนยันการชำระรายการอื่นไปแล้ว");
        }
        try {
            p.approveByAdmin(admin.userId(), req.evidence().trim(), blankToNull(req.notes()), Instant.now(clock));
            Payment saved = save(p);
            events.confirmed(saved);
            return toDetail(saved);
        } catch (RuntimeException e) {
            if (claimed) references.release(ref);
            throw e;
        }
    }

    public AdminPaymentDetail reject(CurrentUser user, String paymentId, RejectRequest req) {
        CurrentUser admin = user.require(Role.ADMIN);
        Payment p = find(paymentId);
        p.rejectByAdmin(admin.userId(), req.reason().trim(), blankToNull(req.notes()), Instant.now(clock));
        return toDetail(save(p));
    }

    // ---------- ช่วย ----------

    private Payment find(String paymentId) {
        return payments.findById(paymentId).orElseThrow(() -> ApiException.notFound("ไม่พบรายการชำระเงิน " + paymentId));
    }

    /** มี admin อีกคนตัดสินรายการเดียวกันไปก่อน → version ไม่ตรง → 409 */
    private Payment save(Payment p) {
        try {
            return payments.save(p);
        } catch (OptimisticLockingFailureException e) {
            throw ApiException.conflict("ALREADY_DECIDED", "รายการนี้ถูกดำเนินการโดยผู้ดูแลคนอื่นแล้ว กรุณาโหลดข้อมูลใหม่");
        }
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    private AdminPaymentRow toRow(Payment p) {
        BookingInfo b = bookings.findById(p.getBookingId()).orElse(null);
        PaymentProof last = p.latestProof();
        return new AdminPaymentRow(p.getPaymentId(), p.getBookingId(), p.getCustomerId(),
            b == null ? "-" : b.customerName(), p.getShopId(), b == null ? "-" : b.petName() + " • " + b.serviceName(),
            p.getPaymentType(), p.getAmount(), p.getStatus(), p.getConfirmationSource(),
            last == null ? null : last.getSubmittedAt(), last == null ? null : last.getVerificationStatus(),
            last == null ? null : last.getReviewStatus(), p.getProofs().size());
    }

    private AdminPaymentDetail toDetail(Payment p) {
        BookingInfo b = bookings.findById(p.getBookingId()).orElse(null);
        return new AdminPaymentDetail(toRow(p), b == null ? null : b.appointmentAt(), b == null ? null : pricing.netAmount(b),
            p.getConfirmedBy(), p.getConfirmedAt(), p.getCreatedAt(), p.getUpdatedAt(), p.isAwaitingAdmin(),
            p.getProofs().stream().map(AdminProof::of).toList());
    }
}
