package com.example.project.owner;

import java.util.List;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;
import com.example.project.owner.PayoutScheduleDtos.ChangeScheduleRequest;
import com.example.project.owner.PayoutScheduleDtos.PayoutScheduleResponse;
import com.example.project.external.auth.CurrentUserProvider;
import com.example.project.external.auth.Role;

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
        currentUser.get().require(Role.OWNER, Role.ADMIN, Role.SHOP);
        return service.active();
    }

    @GetMapping
    public List<PayoutScheduleResponse> history() {
        currentUser.get().require(Role.OWNER, Role.ADMIN);
        return service.history();
    }

    @PutMapping("/active")
    public PayoutScheduleResponse change(@Valid @RequestBody ChangeScheduleRequest request) {
        var user = currentUser.get().require(Role.OWNER);
        return service.change(request, user.userId());
    }
}
