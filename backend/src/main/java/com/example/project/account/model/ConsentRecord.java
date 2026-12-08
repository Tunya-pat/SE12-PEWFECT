package com.example.project.account.model;

import java.time.Instant;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

@Document(collection = "consent_records")
public record ConsentRecord(
        @Id String id,
        String userId,
        String documentType,
        String documentVersion,
        boolean accepted,
        Instant acceptedAt
) {}
