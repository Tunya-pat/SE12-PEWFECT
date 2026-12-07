package com.example.project.admin.moderation.model;

import java.time.Instant;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

@Document(collection = "account_restrictions")
public record AccountRestriction(
        @Id String id,
        String targetType,
        String targetId,
        String reason,
        String status,
        Instant startAt,
        Instant endAt,
        String actionBy
) {}
