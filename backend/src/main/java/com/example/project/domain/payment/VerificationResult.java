package com.example.project.domain.payment;

import java.math.BigDecimal;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

/** ข้อมูลที่ Slip Verification Service อ่านได้จากสลิป (ใช้ในขั้นที่ 4) */
public record VerificationResult(
    @Field(targetType = FieldType.DECIMAL128) BigDecimal amount,
    String destinationAccount,
    boolean destinationVerified
) {}
