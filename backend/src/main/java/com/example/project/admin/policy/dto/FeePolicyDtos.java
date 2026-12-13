package com.example.project.admin.policy.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

import com.example.project.admin.policy.model.PlatformFeePolicy;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import com.example.project.admin.policy.model.PolicyState;

public final class FeePolicyDtos {
    private FeePolicyDtos() {}

    public record CreateFeePolicyRequest(
        @NotNull(message = "กรุณาระบุอัตราค่าธรรมเนียม")
        @DecimalMin(value = "0", message = "อัตราค่าธรรมเนียมต้องไม่ติดลบ")
        @DecimalMax(value = "30", message = "อัตราค่าธรรมเนียมต้องไม่เกิน 30%")
        @Digits(integer = 2, fraction = 2, message = "ทศนิยมได้ไม่เกิน 2 ตำแหน่ง")
        BigDecimal feeRate,
        @NotNull(message = "กรุณาระบุวันที่มีผลบังคับใช้")
        LocalDate effectiveDate,
        @Size(max = 300, message = "หมายเหตุยาวได้ไม่เกิน 300 ตัวอักษร")
        String note
    ) {}

    public record FeePolicyResponse(
        String feePolicyId, BigDecimal feeRate, LocalDate effectiveDate, boolean isActive, PolicyState state,
        String note, String updatedBy, Instant createdAt, Instant updatedAt
    ) {
        public static FeePolicyResponse of(PlatformFeePolicy p, PolicyState state) {
            return new FeePolicyResponse(p.getFeePolicyId(), p.getFeeRate(), p.getEffectiveDate(), p.isActive(), state,
                p.getNote(), p.getUpdatedBy(), p.getCreatedAt(), p.getUpdatedAt());
        }
    }
}
