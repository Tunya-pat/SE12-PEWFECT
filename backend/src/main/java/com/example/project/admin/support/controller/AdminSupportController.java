package com.example.project.admin.support.controller;

import com.example.project.account.service.AccountAccess;
import com.example.project.admin.support.dto.SupportDtos.*;
import com.example.project.admin.support.service.SupportService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@RestController
@RequestMapping("/api/admin")
public class AdminSupportController {
    private final SupportService support;
    private final AccountAccess access;

    private final org.springframework.data.mongodb.core.MongoTemplate mongo;

    private com.example.project.account.model.User permitted(HttpServletRequest request, String permission) {
        var user = access.requireUser(request);
        String role = AccountAccess.role(user);
        if (role.equals("admin")) return user;
        if (role.equals("staff")) {
            var grants = mongo.findById(user.id(), com.example.project.admin.staff.model.StaffPermission.class);
            if (grants != null && grants.permissions().contains(permission)) return user;
        }
        throw new org.springframework.web.server.ResponseStatusException(HttpStatus.FORBIDDEN);
    }

    public AdminSupportController(SupportService support, AccountAccess access, org.springframework.data.mongodb.core.MongoTemplate mongo) {
        this.support = support;
        this.access = access;
        this.mongo = mongo;
    }

    @GetMapping("/tickets")
    public List<Ticket> tickets(HttpServletRequest request) {
        return support.tickets(permitted(request, "tickets"), true);
    }

    @GetMapping(value = "/tickets/events", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public ResponseEntity<SseEmitter> events(HttpServletRequest request) {
        return ResponseEntity.ok().header("X-Accel-Buffering", "no")
                .body(support.subscribe(permitted(request, "tickets"), true));
    }

    @PatchMapping("/tickets/{id}")
    public Ticket update(@PathVariable String id, @Valid @RequestBody TicketUpdate input, HttpServletRequest request) {
        return support.updateTicket(id, permitted(request, "tickets"), input);
    }

    @GetMapping("/tickets/{id}/messages")
    public List<Message> messages(@PathVariable String id, HttpServletRequest request) {
        return support.messages(id, permitted(request, "tickets"), true);
    }

    @PostMapping("/tickets/{id}/messages")
    @ResponseStatus(HttpStatus.CREATED)
    public Message send(@PathVariable String id, @Valid @RequestBody MessageInput input, HttpServletRequest request) {
        return support.send(id, permitted(request, "tickets"), true, input);
    }

    @GetMapping("/faqs")
    public List<Faq> faqs(HttpServletRequest request) {
        permitted(request, "faq");
        return support.faqs(true);
    }

    @PostMapping("/faqs")
    @ResponseStatus(HttpStatus.CREATED)
    public Faq createFaq(@Valid @RequestBody FaqInput input, HttpServletRequest request) {
        return support.publishFaq(null, input, permitted(request, "faq"));
    }

    @PutMapping("/faqs/{id}")
    public Faq updateFaq(@PathVariable String id, @Valid @RequestBody FaqInput input, HttpServletRequest request) {
        return support.publishFaq(id, input, permitted(request, "faq"));
    }
}
