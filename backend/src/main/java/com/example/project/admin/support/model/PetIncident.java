package com.example.project.admin.support.model;

import java.time.Instant;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

@Document(collection = "pet_incidents")
public record PetIncident(
        @Id String id,
        String ticketId,
        String reporterId,
        String incidentType,
        String severity,
        String description,
        String status,
        String assignedTo,
        Instant resolvedAt
) {}
