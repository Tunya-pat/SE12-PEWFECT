package com.example.project.admin.review;

import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;
import com.example.project.admin.review.AdminPaymentDtos.*;
import com.example.project.external.auth.CurrentUserProvider;
import com.example.project.domain.payment.PaymentStatus;
import com.example.project.domain.payment.PaymentType;

@RestController
@RequestMapping("/api/admin/payments")
public class AdminPaymentController {
    private final AdminPaymentService service;
    private final CurrentUserProvider currentUser;

    public AdminPaymentController(AdminPaymentService service, CurrentUserProvider currentUser) {
        this.service = service;
        this.currentUser = currentUser;
    }

    /** ?status=PENDING_REVIEW&type=DEPOSIT&q=0842&page=0&size=20 (ทุกตัวไม่บังคับ) */
    @GetMapping
    public PageResponse<AdminPaymentRow> list(@RequestParam(required = false) PaymentStatus status,
                                              @RequestParam(required = false) PaymentType type,
                                              @RequestParam(required = false) String q,
                                              @RequestParam(defaultValue = "0") int page,
                                              @RequestParam(defaultValue = "20") int size) {
        return service.list(currentUser.get(), status, type, q, page, size);
    }

    @GetMapping("/stats")
    public ReviewStats stats() {
        return service.stats(currentUser.get());
    }

    @GetMapping("/{paymentId}")
    public AdminPaymentDetail detail(@PathVariable String paymentId) {
        return service.detail(currentUser.get(), paymentId);
    }

    @PostMapping("/{paymentId}/confirm")
    public AdminPaymentDetail confirm(@PathVariable String paymentId, @Valid @RequestBody ConfirmRequest request) {
        return service.confirm(currentUser.get(), paymentId, request);
    }

    @PostMapping("/{paymentId}/reject")
    public AdminPaymentDetail reject(@PathVariable String paymentId, @Valid @RequestBody RejectRequest request) {
        return service.reject(currentUser.get(), paymentId, request);
    }
}
