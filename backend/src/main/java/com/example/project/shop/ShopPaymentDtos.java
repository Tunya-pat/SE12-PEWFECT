package com.example.project.shop;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import com.example.project.external.booking.BookingInfo;
import com.example.project.domain.payment.ConfirmationSource;
import com.example.project.domain.payment.Payment;
import com.example.project.domain.payment.PaymentProof;
import com.example.project.domain.payment.PaymentStatus;
import com.example.project.domain.payment.PaymentType;
import com.example.project.domain.payment.ReviewStatus;
import com.example.project.domain.payment.VerificationStatus;

/**
 * ข้อมูลที่ผู้แทนร้านค้าเห็น — อ่านอย่างเดียว
 * ไม่ส่งไฟล์สลิป, หลักฐาน/บันทึกภายในของ admin และเลขอ้างอิงธุรกรรมของลูกค้า
 */
public final class ShopPaymentDtos {
    private ShopPaymentDtos() {}

    public record ShopBooking(String bookingId, String customerName, String customerPhone, String petName, String petBreed,
                              String serviceName, LocalDateTime appointmentAt, String bookingStatus,
                              BigDecimal totalAmount, BigDecimal discount, BigDecimal netAmount) {
        static ShopBooking of(BookingInfo b, BigDecimal net) {
            return new ShopBooking(b.bookingId(), b.customerName(), b.customerPhone(), b.petName(), b.petBreed(), b.serviceName(),
                b.appointmentAt(), b.status(), b.totalPrice(), b.totalPrice().subtract(net).max(BigDecimal.ZERO), net);
        }
    }

    /** สลิปล่าสุดของงวด (เฉพาะสถานะ ไม่มีไฟล์) */
    public record ShopProof(int attemptNo, Instant submittedAt, VerificationStatus verificationStatus, ReviewStatus reviewStatus,
                            String failureReason, String rejectionReason) {
        static ShopProof of(PaymentProof p) {
            return p == null ? null : new ShopProof(p.getAttemptNo(), p.getSubmittedAt(), p.getVerificationStatus(),
                p.getReviewStatus(), p.getFailureReason(), p.getRejectionReason());
        }
    }

    public record ShopPayment(String paymentId, PaymentType paymentType, BigDecimal amount, PaymentStatus status,
                              ConfirmationSource confirmationSource, Instant confirmedAt, int attemptCount, ShopProof latestProof,
                              boolean paidOutToShop) {
        static ShopPayment of(Payment p) {
            return p == null ? null : new ShopPayment(p.getPaymentId(), p.getPaymentType(), p.getAmount(), p.getStatus(),
                p.getConfirmationSource(), p.getConfirmedAt(), p.getProofs().size(), ShopProof.of(p.latestProof()),
                p.getPayoutId() != null);
        }
    }

    public record ShopPart(BigDecimal amount, ShopPayStatus status, boolean viaFull, ShopPayment payment) {
        static ShopPart of(ShopPaymentView.Part part) {
            return new ShopPart(part.amount(), part.status(), part.viaFull(), ShopPayment.of(part.payment()));
        }
    }

    public record ShopBookingPayment(ShopBooking booking, ShopPart deposit, ShopPart balance, ShopPayStatus overall,
                                     boolean partiallyPaid, BigDecimal paidAmount, BigDecimal outstandingAmount, Instant lastConfirmedAt) {
        static ShopBookingPayment of(BookingInfo b, BigDecimal net, ShopPaymentView.Result r) {
            return new ShopBookingPayment(ShopBooking.of(b, net), ShopPart.of(r.deposit()), ShopPart.of(r.balance()), r.overall(),
                r.partiallyPaid(), r.paidAmount(), r.outstandingAmount(), r.lastConfirmedAt());
        }
    }

    /** รายละเอียด: เพิ่มประวัติทุกงวด (รวมงวดที่ถูกปฏิเสธ/เปลี่ยนเส้นทาง) */
    public record ShopBookingPaymentDetail(ShopBookingPayment summary, List<ShopPayment> history) {}

    public record ShopInfoResponse(String shopId, String name) {}

    /** counts นับจากทั้งหมดของร้าน (ไม่ขึ้นกับตัวกรอง) ใช้ทำการ์ด/ชิปสถานะ */
    public record ShopBookingPaymentList(ShopInfoResponse shop, Map<ShopPayStatus, Long> counts, int total,
                                         List<ShopBookingPayment> items) {}
}
