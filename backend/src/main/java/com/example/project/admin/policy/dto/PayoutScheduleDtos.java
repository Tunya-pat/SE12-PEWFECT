package com.example.project.admin.policy.dto;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.LocalTime;

import com.example.project.admin.policy.model.PayoutFrequency;
import com.example.project.admin.policy.model.PayoutSchedule;
import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public final class PayoutScheduleDtos {
    private PayoutScheduleDtos() {}

    /**
     * payoutDay — WEEKLY: 0 (อาทิตย์) … 6 (เสาร์), MONTHLY: 1–28 หรือ -1 (สิ้นเดือน), DAILY: ไม่ต้องส่ง
     * payoutTime — "HH:mm" (ไม่ส่ง = 14:00)
     */
    public record ChangeScheduleRequest(
        @NotNull(message = "กรุณาเลือกรอบการจ่ายเงิน") PayoutFrequency frequency,
        Integer payoutDay,
        @JsonFormat(pattern = "HH:mm") LocalTime payoutTime,
        @Size(max = 300, message = "หมายเหตุยาวได้ไม่เกิน 300 ตัวอักษร") String note) {}

    public record PayoutScheduleResponse(String scheduleId, PayoutFrequency frequency, Integer payoutDay,
                                         @JsonFormat(pattern = "HH:mm") LocalTime payoutTime, String note,
                                         LocalDateTime nextPayoutDate, boolean isActive, String updatedBy,
                                         Instant createdAt, Instant updatedAt) {
        public static PayoutScheduleResponse of(PayoutSchedule s) {
            return new PayoutScheduleResponse(s.getScheduleId(), s.getFrequency(), s.getPayoutDay(), s.getPayoutTime(),
                s.getNote(), s.getNextPayoutDate(), s.isActive(), s.getUpdatedBy(), s.getCreatedAt(), s.getUpdatedAt());
        }
    }
}
