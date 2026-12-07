package com.example.project.customer;

import java.net.URI;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.core.io.InputStreamResource;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import com.example.project.customer.PaymentDtos.BookingPaymentSummary;
import com.example.project.customer.PaymentDtos.PaymentResponse;
import com.example.project.external.auth.CurrentUserProvider;
import com.example.project.domain.payment.PaymentType;

@RestController
@RequestMapping("/api")
public class PaymentController {
    private final PaymentService service;
    private final CurrentUserProvider currentUser;

    public PaymentController(PaymentService service, CurrentUserProvider currentUser) {
        this.service = service;
        this.currentUser = currentUser;
    }

    /** ภาพรวมการชำระเงินของการจอง: ยอดสุทธิ มัดจำ ยอดที่ชำระแล้ว งวดที่ชำระได้ และรายการชำระทั้งหมด */
    @GetMapping("/bookings/{bookingId}/payments")
    public BookingPaymentSummary summary(@PathVariable String bookingId) {
        return service.summary(currentUser.get(), bookingId);
    }

    /** ลูกค้าส่งสลิป (multipart/form-data): paymentType, slip, transferredAt?, note? */
    @PostMapping(path = "/bookings/{bookingId}/payments", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<PaymentResponse> submit(
        @PathVariable String bookingId,
        @RequestParam PaymentType paymentType,
        @RequestPart("slip") MultipartFile slip,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime transferredAt,
        @RequestParam(required = false) String note
    ) {
        PaymentResponse created = service.submitSlip(currentUser.get(), bookingId, paymentType, slip, transferredAt, note);
        return ResponseEntity.created(URI.create("/api/payments/" + created.paymentId())).body(created);
    }

    /** การจองของลูกค้าที่ login อยู่ พร้อมภาพรวมการชำระเงินของแต่ละการจอง */
    @GetMapping("/bookings/mine/payments")
    public List<PaymentDtos.CustomerBookingPayment> myBookings() {
        return service.myBookings(currentUser.get());
    }

    @GetMapping("/payments/mine")
    public List<PaymentResponse> mine() {
        return service.mine(currentUser.get());
    }

    @GetMapping("/payments/{paymentId}")
    public PaymentResponse get(@PathVariable String paymentId) {
        return service.get(currentUser.get(), paymentId);
    }

    @GetMapping("/payments/{paymentId}/proofs/{proofId}/slip")
    public ResponseEntity<InputStreamResource> slip(@PathVariable String paymentId, @PathVariable String proofId) {
        PaymentService.SlipFile file = service.slip(currentUser.get(), paymentId, proofId);
        return ResponseEntity.ok()
            .contentType(MediaType.parseMediaType(file.contentType()))
            .cacheControl(CacheControl.noStore())
            .body(new InputStreamResource(file.data()));
    }
}
