package com.example.project.promotion.controller;

import java.util.List;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import com.example.project.external.auth.CurrentUserProvider;
import com.example.project.promotion.dto.LoyaltyDtos.LoyaltyRuleRequest;
import com.example.project.promotion.dto.LoyaltyDtos.LoyaltyRuleView;
import com.example.project.promotion.service.LoyaltyRuleService;

/** แอดมิน: กติกาคะแนนสะสม */
@RestController
@RequestMapping("/api/admin/loyalty-rules")
public class LoyaltyRuleController {
    private final LoyaltyRuleService service;
    private final CurrentUserProvider currentUser;

    public LoyaltyRuleController(LoyaltyRuleService service, CurrentUserProvider currentUser) {
        this.service = service;
        this.currentUser = currentUser;
    }

    @GetMapping
    public List<LoyaltyRuleView> list() {
        return service.list(currentUser.get());
    }

    /** บันทึกกติกาใหม่ แล้วคืนประวัติทั้งหมด */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public List<LoyaltyRuleView> create(@Valid @RequestBody LoyaltyRuleRequest req) {
        return service.create(currentUser.get(), req);
    }
}
