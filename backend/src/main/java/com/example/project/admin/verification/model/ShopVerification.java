package com.example.project.admin.verification.model;

import java.time.Instant;
import java.util.List;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

@Document(collection = "shop_verifications")
public record ShopVerification(
        @Id String id,
        String shopId,
        List<String> documentUrls,
        String status,
        String rejectionReason,
        String reviewedBy,
        Instant submittedAt,
        Instant reviewedAt,
        String registrationNumber,
        String signatory
) {}
