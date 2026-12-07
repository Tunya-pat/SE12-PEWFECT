package com.example.project.admin.moderation.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

@Document(collection = "dispute_cases")
public record DisputeCase(
        @Id String id,
        String reporterId,
        String shopId,
        String bookingId,
        String transactionId,
        String description,
        List<String> evidenceUrls,
        String status,
        String decision,
        @Field(targetType = FieldType.DECIMAL128) BigDecimal refundAmount,
        String handledBy,
        Instant createdAt,
        Instant resolvedAt
) {}
