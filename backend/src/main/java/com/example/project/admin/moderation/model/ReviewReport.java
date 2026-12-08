package com.example.project.admin.moderation.model;

import java.time.Instant;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

@Document(collection = "review_reports")
public record ReviewReport(
        @Id String id,
        String reviewId,
        String reportedBy,
        String reason,
        String status,
        String decision,
        String reviewedBy,
        Instant reviewedAt
) {}
