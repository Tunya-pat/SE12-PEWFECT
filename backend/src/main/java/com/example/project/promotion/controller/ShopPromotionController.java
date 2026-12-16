package com.example.project.promotion.controller;

import java.util.List;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import com.example.project.external.auth.CurrentUserProvider;
import com.example.project.promotion.dto.PromotionDtos.PromotionPrecheck;
import com.example.project.promotion.dto.PromotionDtos.PromotionRequest;
import com.example.project.promotion.dto.PromotionDtos.ShopServices;
import com.example.project.promotion.dto.PromotionDtos.StatusUpdateRequest;
import com.example.project.promotion.model.Promotion;
import com.example.project.promotion.service.PromotionService;

/** ร้านค้า: จัดการโปรโมชั่นของร้านตัวเอง (ร้านมาจากผู้ใช้ที่ login) */
@RestController
@RequestMapping("/api/shop/promotions")
public class ShopPromotionController {
    private final PromotionService service;
    private final CurrentUserProvider currentUser;

    public ShopPromotionController(PromotionService service, CurrentUserProvider currentUser) {
        this.service = service;
        this.currentUser = currentUser;
    }

    @GetMapping
    public List<Promotion> list() {
        return service.list(currentUser.get());
    }

    /** ร้านและรายการบริการ (ใช้เลือกบริการที่เข้าร่วม) */
    @GetMapping("/services")
    public ShopServices services() {
        return service.services(currentUser.get());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Promotion create(@Valid @RequestBody PromotionRequest req) {
        return service.create(currentUser.get(), req);
    }

    /** ตรวจเบื้องต้นก่อนบันทึก: จะอนุมัติอัตโนมัติหรือต้องรอแอดมิน (ไม่บันทึกข้อมูล) */
    @PostMapping("/precheck")
    public PromotionPrecheck precheck(@RequestParam(required = false) String promotionId,
                                      @Valid @RequestBody PromotionRequest req) {
        return service.precheck(currentUser.get(), promotionId, req);
    }

    @PutMapping("/{promotionId}")
    public Promotion update(@PathVariable String promotionId, @Valid @RequestBody PromotionRequest req) {
        return service.update(currentUser.get(), promotionId, req);
    }

    @PatchMapping("/{promotionId}/status")
    public Promotion updateStatus(@PathVariable String promotionId, @Valid @RequestBody StatusUpdateRequest req) {
        return service.updateStatus(currentUser.get(), promotionId, req.status());
    }
}
