package com.example.project.account.model;

import java.time.Instant;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

@Document(collection = "otp_verifications")
public record OTPVerification(
        @Id String id,
        String userId,
        String contact,
        String purpose,
        String otpHash,
        Instant expiresAt,
        int attempts,
        Instant verifiedAt
) {}
