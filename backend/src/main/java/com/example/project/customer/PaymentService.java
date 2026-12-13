package com.example.project.customer;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import org.bson.types.ObjectId;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import com.example.project.customer.PaymentDtos.BookingPaymentSummary;
import com.example.project.customer.PaymentDtos.CustomerBookingPayment;
import com.example.project.customer.PaymentDtos.PaymentResponse;
import com.example.project.common.ApiException;
import com.example.project.external.booking.BookingGateway;
import com.example.project.external.booking.BookingInfo;
import com.example.project.external.auth.CurrentUser;
import com.example.project.domain.payment.Payment;
import com.example.project.domain.payment.PaymentEvents;
import com.example.project.domain.payment.PaymentProof;
import com.example.project.domain.payment.PaymentRepository;
import com.example.project.domain.payment.PaymentRules;
import com.example.project.domain.payment.PaymentStatus;
import com.example.project.domain.payment.PaymentType;
import com.example.project.external.pricing.PricingService;
import com.example.project.external.auth.Role;
import com.example.project.external.shop.ShopGateway;
import com.example.project.external.shop.ShopInfo;
import com.example.project.domain.payment.SlipChecker;
import com.example.project.domain.payment.SlipReferenceRegistry;
import com.example.project.domain.payment.SlipStorage;
import com.example.project.domain.payment.VerificationOutcome;
import com.example.project.domain.payment.VerificationStatus;

@Service
public class PaymentService {
    private static final Logger log = LoggerFactory.getLogger(PaymentService.class);
    private static final int MAX_NOTE = 500;

    private final PaymentRepository payments;
    private final BookingGateway bookings;
    private final PricingService pricing;
    private final SlipStorage slips;
    private final SlipChecker checker;
    private final SlipReferenceRegistry references;
    private final PaymentEvents events;
    private final ShopGateway shops;
    private final Clock clock;

    public PaymentService(PaymentRepository payments, BookingGateway bookings, PricingService pricing, SlipStorage slips,
                          SlipChecker checker, SlipReferenceRegistry references, PaymentEvents events, ShopGateway shops, Clock clock) {
        this.payments = payments;
        this.bookings = bookings;
        this.pricing = pricing;
        this.slips = slips;
        this.checker = checker;
        this.references = references;
        this.events = events;
        this.shops = shops;
        this.clock = clock;
    }

    // ---------- สิทธิ์ ----------

    /** ลูกค้าเห็นเฉพาะการจองของตัวเอง, ร้านเห็นเฉพาะการจองของร้าน, admin/owner เห็นทั้งหมด */
    static boolean canView(CurrentUser user, String customerId, String shopId) {
        if (user.hasAnyRole(Role.ADMIN, Role.OWNER)) return true;
        if (user.hasAnyRole(Role.CUSTOMER) && user.userId().equals(customerId)) return true;
        return user.hasAnyRole(Role.SHOP) && user.shopId() != null && user.shopId().equals(shopId);
    }

    /** ไม่มีสิทธิ์ = ตอบว่าไม่พบ (ไม่บอกว่ามีการจองนี้อยู่จริง) */
    private BookingInfo viewableBooking(CurrentUser user, String bookingId) {
        BookingInfo b = bookings.findById(bookingId).orElse(null);
        if (b == null || !canView(user, b.customerId(), b.shopId())) throw ApiException.notFound("ไม่พบการจอง " + bookingId);
        return b;
    }

    private Payment viewablePayment(CurrentUser user, String paymentId) {
        Payment p = payments.findById(paymentId).orElse(null);
        if (p == null || !canView(user, p.getCustomerId(), p.getShopId())) throw ApiException.notFound("ไม่พบรายการชำระเงิน " + paymentId);
        return p;
    }

    // ---------- อ่าน ----------

    public BookingPaymentSummary summary(CurrentUser user, String bookingId) {
        return summaryOf(viewableBooking(user, bookingId));
    }

    private BookingPaymentSummary summaryOf(BookingInfo booking) {
        String bookingId = booking.bookingId();
        List<Payment> list = payments.findByBookingIdOrderByCreatedAtAsc(bookingId);
        BigDecimal net = pricing.netAmount(booking);
        BigDecimal paid = PaymentRules.paidAmount(list);
        String reason = cannotSubmitReason(booking, list);
        return new BookingPaymentSummary(booking.bookingId(), booking.shopId(), booking.status(), net, PaymentRules.depositOf(net), paid,
            net.subtract(paid).max(BigDecimal.ZERO), PaymentRules.stage(list), PaymentRules.allowedTypes(list),
            reason == null, reason, list.stream().map(PaymentResponse::of).toList());
    }

    /** การจองทั้งหมดของลูกค้าที่ login อยู่ พร้อมภาพรวมการชำระเงิน (นัดใกล้สุดก่อน) */
    public List<CustomerBookingPayment> myBookings(CurrentUser user) {
        user.require(Role.CUSTOMER);
        return bookings.findByCustomerId(user.userId()).stream()
            .sorted(Comparator.comparing(BookingInfo::appointmentAt, Comparator.nullsLast(Comparator.naturalOrder())))
            .map(b -> {
                BookingPaymentSummary s = summaryOf(b);
                String shopName = shops.findById(b.shopId()).map(ShopInfo::name).orElse(b.shopId());
                return new CustomerBookingPayment(b.bookingId(), b.shopId(), shopName, b.serviceName(), b.petName(), b.petBreed(),
                    b.appointmentAt(), b.totalPrice(), b.totalPrice().subtract(s.netAmount()).max(BigDecimal.ZERO), s);
            }).toList();
    }

    public PaymentResponse get(CurrentUser user, String paymentId) {
        return PaymentResponse.of(viewablePayment(user, paymentId));
    }

    /** ประวัติการชำระเงินของลูกค้าที่ login อยู่ (ใหม่สุดก่อน) */
    public List<PaymentResponse> mine(CurrentUser user) {
        user.require(Role.CUSTOMER);
        return payments.findByCustomerIdOrderByUpdatedAtDesc(user.userId()).stream().map(PaymentResponse::of).toList();
    }

    public record SlipFile(java.io.InputStream data, String contentType) {}

    /** รูปสลิป: ลูกค้าเจ้าของ และ admin/owner เท่านั้น (ร้านค้าไม่เห็นสลิป เห็นแค่ผลการตรวจ) */
    public SlipFile slip(CurrentUser user, String paymentId, String proofId) {
        Payment p = viewablePayment(user, paymentId);
        if (user.hasAnyRole(Role.SHOP) && !user.hasAnyRole(Role.ADMIN, Role.OWNER)) throw ApiException.forbidden("ร้านค้าไม่สามารถดูรูปสลิปได้");
        PaymentProof proof = p.getProofs().stream().filter(x -> x.getProofId().equals(proofId)).findFirst()
            .orElseThrow(() -> ApiException.notFound("ไม่พบสลิป " + proofId));
        return slips.open(proof.getSlipFileId()).map(in -> new SlipFile(in, proof.getSlipContentType()))
            .orElseThrow(() -> ApiException.notFound("ไม่พบไฟล์สลิป"));
    }

    // ---------- ส่งสลิป ----------

    private static String cannotSubmitReason(BookingInfo booking, List<Payment> list) {
        if (booking.isCancelled()) return "การจองนี้ถูกยกเลิกแล้ว";
        if (list.stream().anyMatch(Payment::isOpen)) return "มีสลิปรอตรวจสอบอยู่ กรุณารอผลก่อนส่งใหม่";
        if (PaymentRules.stage(list) == PaymentRules.Stage.FULLY_PAID) return "การจองนี้ชำระครบแล้ว";
        return null;
    }

    public PaymentResponse submitSlip(CurrentUser user, String bookingId, PaymentType type, MultipartFile file,
                                      LocalDateTime transferredAt, String note) {
        user.require(Role.CUSTOMER);
        BookingInfo booking = viewableBooking(user, bookingId);
        List<Payment> list = payments.findByBookingIdOrderByCreatedAtAsc(bookingId);

        String reason = cannotSubmitReason(booking, list);
        if (reason != null) throw ApiException.conflict("CANNOT_SUBMIT", reason);
        if (!PaymentRules.allowedTypes(list).contains(type)) {
            throw ApiException.conflict("PAYMENT_TYPE_NOT_ALLOWED", "ตอนนี้ชำระได้เฉพาะ " + PaymentRules.allowedTypes(list));
        }
        if (transferredAt != null && transferredAt.isAfter(LocalDateTime.now(clock))) {
            throw ApiException.badRequest("TRANSFERRED_AT_IN_FUTURE", "วันเวลาที่โอนต้องไม่เป็นเวลาในอนาคต");
        }
        String cleanNote = note == null || note.isBlank() ? null : note.trim();
        if (cleanNote != null && cleanNote.length() > MAX_NOTE) {
            throw ApiException.badRequest("NOTE_TOO_LONG", "หมายเหตุยาวได้ไม่เกิน " + MAX_NOTE + " ตัวอักษร");
        }

        SlipStorage.SlipUpload upload = slips.validate(file);
        Instant now = Instant.now(clock);
        BigDecimal amount = PaymentRules.amountFor(type, pricing.netAmount(booking), list);
        // สลิปเดิมไม่ผ่าน → ส่งใหม่ในงวดเดิม (attemptNo + 1) / ไม่งั้นเปิดงวดใหม่
        Payment payment = list.stream()
            .filter(p -> p.getPaymentType() == type && p.getStatus() == PaymentStatus.REJECTED)
            .max(Comparator.comparing(Payment::getCreatedAt))
            .orElseGet(() -> Payment.create(new ObjectId().toHexString(), bookingId, booking.customerId(), booking.shopId(), type, now));

        SlipStorage.StoredSlip stored = slips.store(upload, payment.getPaymentId());
        String proofId = new ObjectId().toHexString();
        String url = "/api/payments/" + payment.getPaymentId() + "/proofs/" + proofId + "/slip";
        payment.submitProof(new PaymentProof(proofId, url, stored.fileId(), stored.contentType(), now, transferredAt, cleanNote), amount, now);
        Payment saved;
        try {
            saved = payments.save(payment);
        } catch (DuplicateKeyException | OptimisticLockingFailureException e) {
            slips.delete(stored.fileId());
            throw ApiException.conflict("PAYMENT_UNDER_REVIEW", "มีสลิปของการจองนี้รอตรวจสอบอยู่แล้ว");
        } catch (RuntimeException e) {
            slips.delete(stored.fileId());
            throw e;
        }
        // บันทึกสลิปแล้ว (PENDING) → ตรวจอัตโนมัติต่อ ถ้าขั้นนี้พัง สลิปยังอยู่ให้ admin ตรวจได้
        return PaymentResponse.of(verify(saved, proofId, upload, amount));
    }

    /** ตรวจสลิปด้วย Slip Verification Service แล้วเปลี่ยนสถานะงวดตามผล */
    private Payment verify(Payment payment, String proofId, SlipStorage.SlipUpload upload, BigDecimal amount) {
        VerificationOutcome outcome = checker.check(upload.bytes(), upload.contentType(), upload.originalFilename(), amount);
        boolean claimed = false;
        if (outcome.status() == VerificationStatus.VERIFIED) {
            claimed = references.claim(outcome.transactionReference(), payment.getPaymentId(), proofId, Instant.now(clock));
            if (!claimed) {
                outcome = new VerificationOutcome(VerificationStatus.MISMATCH, outcome.provider(), outcome.transactionReference(),
                    outcome.result(), null, "สลิปนี้เคยถูกใช้ชำระเงินไปแล้ว (เลขอ้างอิงซ้ำ) กรุณาใช้สลิปของการโอนครั้งนี้");
            }
        }
        Instant now = Instant.now(clock);
        Payment saved;
        try {
            payment.applyVerification(proofId, outcome, now);
            saved = payments.save(payment);
        } catch (RuntimeException e) {
            if (claimed) references.release(outcome.transactionReference());
            log.error("Saving verification result failed for payment {}", payment.getPaymentId(), e);
            return payments.findById(payment.getPaymentId()).orElse(payment);
        }
        // แจ้งระบบอื่นหลังบันทึกสำเร็จ — ถ้าฝั่งนั้นพัง การยืนยันการชำระยังคงอยู่
        if (saved.getStatus() == PaymentStatus.CONFIRMED) events.confirmed(saved);
        return saved;
    }
}
