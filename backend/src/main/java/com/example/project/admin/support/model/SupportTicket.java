package com.example.project.admin.support.model;

import java.time.Instant;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

@Document(collection = "support_tickets")
public record SupportTicket(
        @Id String id,
        String createdBy,
        String assignedTo,
        String subject,
        String description,
        String bookingId,
        String category,
        String priority,
        String status,
        Instant createdAt,
        Instant updatedAt
) {}
