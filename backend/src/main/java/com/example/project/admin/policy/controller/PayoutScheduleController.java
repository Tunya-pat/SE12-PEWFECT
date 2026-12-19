package com.example.project.admin.policy.controller;

import java.util.List;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;
import com.example.project.admin.policy.dto.PayoutScheduleDtos.ChangeScheduleRequest;
import com.example.project.admin.policy.dto.PayoutScheduleDtos.PayoutScheduleResponse;
import com.example.project.external.auth.CurrentUserProvider;
import com.example.project.external.auth.Role;
import com.example.project.admin.policy.service.PayoutScheduleService;

@RestController
@RequestMapping("/api/payout-schedules")
public class PayoutScheduleController {
    private final PayoutScheduleService service;
    private final CurrentUserProvider currentUser;

    public PayoutScheduleController(PayoutScheduleService service, CurrentUserProvider currentUser) {
        this.service = service;
        this.currentUser = currentUser;
    }

    @GetMapping("/active")
    public PayoutScheduleResponse active() {
        currentUser.get().require(Role.ADMIN, Role.SHOP);
        return service.active();
    }

    @GetMapping
    public List<PayoutScheduleResponse> history() {
        currentUser.get().require(Role.ADMIN);
        return service.history();
    }

    @PutMapping("/active")
    public PayoutScheduleResponse change(@Valid @RequestBody ChangeScheduleRequest request) {
        var user = currentUser.get().require(Role.ADMIN);
        return service.change(request, user.userId());
    }
}
