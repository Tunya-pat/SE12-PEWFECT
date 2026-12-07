package com.example.project.shop;

import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;
import com.example.project.shop.ShopPaymentDtos.ShopBookingPaymentDetail;
import com.example.project.shop.ShopPaymentDtos.ShopBookingPaymentList;
import com.example.project.external.auth.CurrentUserProvider;

@RestController
@RequestMapping("/api/shops/{shopId}/booking-payments")
public class ShopPaymentController {
    private final ShopPaymentService service;
    private final CurrentUserProvider currentUser;

    public ShopPaymentController(ShopPaymentService service, CurrentUserProvider currentUser) {
        this.service = service;
        this.currentUser = currentUser;
    }

    @GetMapping
    public ShopBookingPaymentList list(@PathVariable String shopId,
                                       @RequestParam(required = false) ShopPayStatus status,
                                       @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                       @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                                       @RequestParam(required = false) String q) {
        return service.list(currentUser.get(), shopId, status, from, to, q);
    }

    @GetMapping("/{bookingId}")
    public ShopBookingPaymentDetail detail(@PathVariable String shopId, @PathVariable String bookingId) {
        return service.detail(currentUser.get(), shopId, bookingId);
    }
}
