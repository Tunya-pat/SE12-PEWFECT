package com.example.project.account.model;

import java.time.Instant;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

@Document(collection = "password_resets")
public record PasswordReset(
        @Id String id,
        String userId,
        String tokenHash,
        Instant expiresAt,
        Instant usedAt
) {}
