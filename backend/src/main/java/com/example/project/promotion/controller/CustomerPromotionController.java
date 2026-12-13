package com.example.project.promotion.controller;

import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import com.example.project.external.auth.CurrentUserProvider;
import com.example.project.promotion.dto.BookingPromoDtos.ApplyDiscountRequest;
import com.example.project.promotion.dto.BookingPromoDtos.PromoBookingView;
import com.example.project.promotion.dto.BookingPromoDtos.PromoValidationResult;
import com.example.project.promotion.dto.BookingPromoDtos.ValidateCodeRequest;
import com.example.project.promotion.dto.LoyaltyDtos.MyPoints;
import com.example.project.promotion.service.BookingPromoService;

/** ลูกค้า: โปรโมชั่นและแต้มในหน้าชำระเงิน + แต้มของฉัน */
@RestController
public class CustomerPromotionController {
    private final BookingPromoService service;
    private final CurrentUserProvider currentUser;

    public CustomerPromotionController(BookingPromoService service, CurrentUserProvider currentUser) {
        this.service = service;
        this.currentUser = currentUser;
    }

    /** โปรโมชั่นที่ใช้ได้ แต้มคงเหลือ กติกา และส่วนลดที่ใช้อยู่ของการจองนี้ */
    @GetMapping("/api/promotions/bookings/{bookingId}")
    public PromoBookingView view(@PathVariable String bookingId) {
        return service.view(currentUser.get(), bookingId);
    }

    /** ตรวจโค้ดที่ลูกค้ากรอกเอง (ยังไม่บันทึก) */
    @PostMapping("/api/promotions/bookings/{bookingId}/validate")
    public PromoValidationResult validate(@PathVariable String bookingId, @Valid @RequestBody ValidateCodeRequest req) {
        return service.validateCode(currentUser.get(), bookingId, req.code());
    }

    /** ตั้งโปรโมชั่น/แต้มที่ใช้กับการจอง (แทนของเดิม) — ทำได้จนกว่าจะส่งสลิป */
    @PutMapping("/api/promotions/bookings/{bookingId}/discount")
    public PromoBookingView apply(@PathVariable String bookingId, @Valid @RequestBody ApplyDiscountRequest req) {
        return service.apply(currentUser.get(), bookingId, req);
    }

    @GetMapping("/api/loyalty/me")
    public MyPoints myPoints() {
        return service.myPoints(currentUser.get());
    }
}
