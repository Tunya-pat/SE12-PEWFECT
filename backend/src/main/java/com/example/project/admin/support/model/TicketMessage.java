package com.example.project.admin.support.model;

import java.time.Instant;
import java.util.List;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

@Document(collection = "ticket_messages")
public record TicketMessage(
        @Id String id,
        String ticketId,
        String senderId,
        String message,
        List<String> attachmentUrls,
        Instant sentAt,
        Boolean internal
) {}
