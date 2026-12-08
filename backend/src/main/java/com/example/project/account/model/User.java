package com.example.project.account.model;

import java.time.Instant;
import java.util.List;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

@Document(collection = "users")
public record User(
        @Id String id,
        String email,
        String phone,
        String passwordHash,
        String fullName,
        String address,
        List<String> roles,
        String status,
        String authProvider,
        String providerUserId,
        String restrictionReason,
        String authVersion,
        Instant createdAt,
        Instant updatedAt
) {}
