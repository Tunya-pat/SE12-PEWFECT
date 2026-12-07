package com.example.project.admin.support.controller;

import com.example.project.account.service.AccountAccess;
import com.example.project.admin.support.dto.SupportDtos.*;
import com.example.project.admin.support.service.SupportService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin")
public class AdminSupportController {
    private final SupportService support;
    private final AccountAccess access;

    public AdminSupportController(SupportService support, AccountAccess access) {
        this.support = support;
        this.access = access;
    }

    @GetMapping("/tickets")
    public List<Ticket> tickets(HttpServletRequest request) {
        return support.tickets(access.requireAdmin(request), true);
    }

    @PatchMapping("/tickets/{id}")
    public Ticket update(@PathVariable String id, @Valid @RequestBody TicketUpdate input, HttpServletRequest request) {
        return support.updateTicket(id, access.requireAdmin(request), input);
    }

    @GetMapping("/tickets/{id}/messages")
    public List<Message> messages(@PathVariable String id, HttpServletRequest request) {
        return support.messages(id, access.requireAdmin(request), true);
    }

    @PostMapping("/tickets/{id}/messages")
    @ResponseStatus(HttpStatus.CREATED)
    public Message send(@PathVariable String id, @Valid @RequestBody MessageInput input, HttpServletRequest request) {
        return support.send(id, access.requireAdmin(request), true, input);
    }

    @GetMapping("/faqs")
    public List<Faq> faqs(HttpServletRequest request) {
        access.requireAdmin(request);
        return support.faqs(true);
    }

    @PostMapping("/faqs")
    @ResponseStatus(HttpStatus.CREATED)
    public Faq createFaq(@Valid @RequestBody FaqInput input, HttpServletRequest request) {
        return support.publishFaq(null, input, access.requireAdmin(request));
    }

    @PutMapping("/faqs/{id}")
    public Faq updateFaq(@PathVariable String id, @Valid @RequestBody FaqInput input, HttpServletRequest request) {
        return support.publishFaq(id, input, access.requireAdmin(request));
    }
}
