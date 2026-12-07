package com.example.project.admin.moderation.controller;

import com.example.project.account.service.AccountAccess;
import com.example.project.admin.moderation.service.UserModerationService;
import com.example.project.admin.moderation.service.UserModerationService.AccountRow;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin/users")
public class UserModerationController {
    private final AccountAccess access;
    private final UserModerationService users;

    public UserModerationController(AccountAccess access, UserModerationService users) {
        this.access = access;
        this.users = users;
    }

    public record StatusInput(@NotBlank @Pattern(regexp = "ACTIVE|SUSPENDED") String status,
                              @NotBlank @Size(max = 500) String reason) {}

    @GetMapping
    public List<AccountRow> users(HttpServletRequest request) {
        access.requireAdmin(request);
        return users.list();
    }

    @PatchMapping("/{id}/status")
    public AccountRow changeStatus(@PathVariable String id, @Valid @RequestBody StatusInput input, HttpServletRequest request) {
        access.requireAdmin(request);
        return users.changeStatus(id, input.status(), input.reason());
    }
}
