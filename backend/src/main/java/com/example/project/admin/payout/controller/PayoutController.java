package com.example.project.admin.payout.controller;

import jakarta.validation.Valid;
import java.time.LocalDate;
import java.time.LocalDateTime;
import org.springframework.core.io.InputStreamResource;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import com.example.project.admin.review.AdminPaymentDtos.PageResponse;
import com.example.project.admin.payout.dto.PayoutDtos.*;
import com.example.project.admin.payout.service.PayoutService;
import com.example.project.admin.payout.model.PayoutStatus;
import com.example.project.admin.payout.service.PayoutService.ProofFile;
import com.example.project.external.auth.CurrentUserProvider;

@RestController
@RequestMapping("/api/payouts")
public class PayoutController {
    private final PayoutService service;
    private final CurrentUserProvider currentUser;

    public PayoutController(PayoutService service, CurrentUserProvider currentUser) {
        this.service = service;
        this.currentUser = currentUser;
    }

    /** ยอดที่ยืนยันแล้วแต่ยังไม่ได้จ่ายร้าน แยกตามร้าน (ดูก่อนกดเตรียม) */
    @GetMapping("/candidates")
    public CandidatesResponse candidates(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate periodStart,
                                         @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate periodEnd) {
        return service.candidates(currentUser.get(), periodStart, periodEnd);
    }

    @PostMapping("/prepare")
    @ResponseStatus(HttpStatus.CREATED)
    public PrepareResponse prepare(@Valid @RequestBody PrepareRequest request) {
        return service.prepare(currentUser.get(), request);
    }

    /** ?status=PAID&shopId=SHP-01&page=0&size=20 (ผู้แทนร้านเห็นเฉพาะร้านตัวเอง) */
    @GetMapping
    public PageResponse<PayoutRow> list(@RequestParam(required = false) PayoutStatus status,
                                        @RequestParam(required = false) String shopId,
                                        @RequestParam(defaultValue = "0") int page,
                                        @RequestParam(defaultValue = "20") int size) {
        return service.list(currentUser.get(), status, shopId, page, size);
    }

    @GetMapping("/stats")
    public PayoutStats stats() {
        return service.stats(currentUser.get());
    }

    @GetMapping("/{payoutId}")
    public PayoutDetail detail(@PathVariable String payoutId) {
        return service.detail(currentUser.get(), payoutId);
    }

    /** บันทึกการโอน (multipart/form-data): reference, proof, paidAt?, note? */
    @PostMapping(path = "/{payoutId}/transfer", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public PayoutDetail recordTransfer(
        @PathVariable String payoutId,
        @RequestParam String reference,
        @RequestPart("proof") MultipartFile proof,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime paidAt,
        @RequestParam(required = false) String note
    ) {
        return service.recordTransfer(currentUser.get(), payoutId, paidAt, reference, proof, note);
    }

    @PostMapping("/{payoutId}/fail")
    public PayoutDetail fail(@PathVariable String payoutId, @Valid @RequestBody FailRequest request) {
        return service.markFailed(currentUser.get(), payoutId, request);
    }

    @GetMapping("/{payoutId}/transfer-proof")
    public ResponseEntity<InputStreamResource> transferProof(@PathVariable String payoutId) {
        PayoutService.ProofFile file = service.transferProof(currentUser.get(), payoutId);
        return ResponseEntity.ok()
            .contentType(MediaType.parseMediaType(file.contentType()))
            .cacheControl(CacheControl.noStore())
            .body(new InputStreamResource(file.data()));
    }
}
