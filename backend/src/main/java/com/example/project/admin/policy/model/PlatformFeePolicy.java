package com.example.project.admin.policy.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

/**
 * นโยบายค่าธรรมเนียมแพลตฟอร์ม (S5)
 * - ไม่แก้ไขนโยบายเดิม: เปลี่ยนอัตรา = สร้างนโยบายใหม่พร้อมวันที่มีผล (เก็บประวัติครบ)
 * - isActive = ยังใช้งานได้ (false = ถูกยกเลิกก่อนถึงวันมีผล) — สถานะ ACTIVE/SCHEDULED/ENDED คำนวณจากวันที่
 */
@Document(collection = "platform_fee_policies")
public class PlatformFeePolicy {
    @Id
    private String feePolicyId;
    /** เปอร์เซ็นต์ เช่น 8.50 */
    @Field(targetType = FieldType.DECIMAL128)
    private BigDecimal feeRate;
    private LocalDate effectiveDate;
    @Field("isActive")
    private boolean active = true;
    private String note;
    private String updatedBy;
    private Instant createdAt;
    private Instant updatedAt;

    public PlatformFeePolicy() {}

    public PlatformFeePolicy(BigDecimal feeRate, LocalDate effectiveDate, String note, String updatedBy, Instant now) {
        this.feeRate = feeRate;
        this.effectiveDate = effectiveDate;
        this.note = note;
        this.updatedBy = updatedBy;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public String getFeePolicyId() { return feePolicyId; }
    public BigDecimal getFeeRate() { return feeRate; }
    public LocalDate getEffectiveDate() { return effectiveDate; }
    public boolean isActive() { return active; }
    public String getNote() { return note; }
    public String getUpdatedBy() { return updatedBy; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }

    public void cancel(String by, Instant now) {
        this.active = false;
        this.updatedBy = by;
        this.updatedAt = now;
    }
}
