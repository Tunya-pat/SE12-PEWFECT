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
@RequestMapping("/api/help")
public class HelpController {
    private final SupportService support;
    private final AccountAccess access;

    public HelpController(SupportService support, AccountAccess access) {
        this.support = support;
        this.access = access;
    }

    @GetMapping("/faqs")
    public List<Faq> faqs() {
        return support.faqs(false);
    }

    @GetMapping("/tickets")
    public List<Ticket> tickets(HttpServletRequest request) {
        return support.tickets(access.requireUser(request), false);
    }

    @GetMapping(value = "/tickets/events", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public ResponseEntity<SseEmitter> events(HttpServletRequest request) {
        return ResponseEntity.ok().header("X-Accel-Buffering", "no")
                .body(support.subscribe(access.requireUser(request), false));
    }

    @PostMapping("/tickets")
    @ResponseStatus(HttpStatus.CREATED)
    public Ticket create(@Valid @RequestBody TicketInput input, HttpServletRequest request) {
        return support.create(access.requireUser(request), input);
    }

    @GetMapping("/tickets/{id}/messages")
    public List<Message> messages(@PathVariable String id, HttpServletRequest request) {
        return support.messages(id, access.requireUser(request), false);
    }

    @PostMapping("/tickets/{id}/messages")
    @ResponseStatus(HttpStatus.CREATED)
    public Message send(@PathVariable String id, @Valid @RequestBody MessageInput input, HttpServletRequest request) {
        return support.send(id, access.requireUser(request), false, input);
    }
}
