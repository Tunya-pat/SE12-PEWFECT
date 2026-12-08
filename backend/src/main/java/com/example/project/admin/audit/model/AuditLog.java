package com.example.project.admin.audit.model;

import java.time.Instant;
import org.bson.Document;
import org.springframework.data.annotation.Id;

@org.springframework.data.mongodb.core.mapping.Document(collection = "audit_logs")
public record AuditLog(
        @Id String id,
        String actorId,
        String action,
        String targetType,
        String targetId,
        Document metadata,
        Instant createdAt
) {}
