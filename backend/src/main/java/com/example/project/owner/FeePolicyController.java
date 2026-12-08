package com.example.project.owner;

import java.net.URI;
import java.time.LocalDate;
import java.util.List;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import com.example.project.owner.FeePolicyDtos.CreateFeePolicyRequest;
import com.example.project.owner.FeePolicyDtos.FeePolicyResponse;
import com.example.project.external.auth.CurrentUserProvider;
import com.example.project.external.auth.Role;

@RestController
@RequestMapping("/api/fee-policies")
public class FeePolicyController {
    private final FeePolicyService service;
    private final CurrentUserProvider currentUser;

    public FeePolicyController(FeePolicyService service, CurrentUserProvider currentUser) {
        this.service = service;
        this.currentUser = currentUser;
    }

    /** ประวัตินโยบายทั้งหมด (ใหม่สุดก่อน) */
    @GetMapping
    public List<FeePolicyResponse> list() {
        currentUser.get().require(Role.OWNER, Role.ADMIN);
        return service.list();
    }

    /** นโยบายที่มีผล ณ วันที่ (ไม่ส่ง date = วันนี้) */
    @GetMapping("/current")
    public FeePolicyResponse current(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        currentUser.get().require(Role.OWNER, Role.ADMIN, Role.SHOP);
        return service.current(date);
    }

    @PostMapping
    public ResponseEntity<FeePolicyResponse> create(@Valid @RequestBody CreateFeePolicyRequest request) {
        var user = currentUser.get().require(Role.OWNER);
        FeePolicyResponse created = service.create(request, user.userId());
        return ResponseEntity.created(URI.create("/api/fee-policies/" + created.feePolicyId())).body(created);
    }

    @PostMapping("/{id}/cancel")
    public FeePolicyResponse cancel(@PathVariable String id) {
        var user = currentUser.get().require(Role.OWNER);
        return service.cancel(id, user.userId());
    }
}
