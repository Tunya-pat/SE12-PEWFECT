package com.example.project.admin.policy.model;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.LocalTime;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;

/**
 * รอบการจ่ายเงินให้ร้านค้า (S5) — ใช้งานได้ครั้งละ 1 รอบ (isActive = true)
 * เปลี่ยนรอบ = ปิดรอบเดิม + สร้างรอบใหม่ (เก็บประวัติ)
 */
@Document(collection = "payout_schedules")
public class PayoutSchedule {
    /** ค่าเริ่มต้นสำหรับข้อมูลเก่าที่ยังไม่มีวัน/เวลาโอน */
    public static final LocalTime DEFAULT_TIME = LocalTime.of(14, 0);
    public static final int DEFAULT_WEEKDAY = 5;      // ศุกร์
    public static final int DEFAULT_MONTH_DAY = 1;
    /** payoutDay ของ MONTHLY ที่หมายถึง "วันสุดท้ายของเดือน" */
    public static final int END_OF_MONTH = -1;

    @Id
    private String scheduleId;
    private PayoutFrequency frequency;
    /** WEEKLY: 0=อาทิตย์ … 6=เสาร์, MONTHLY: 1–28 หรือ -1 (สิ้นเดือน), DAILY: null */
    private Integer payoutDay;
    /** เวลาตัดรอบ/โอน (เวลาไทย) */
    private LocalTime payoutTime;
    private String note;
    /** เวลาไทย (local) */
    private LocalDateTime nextPayoutDate;
    @Field("isActive")
    private boolean active;
    private String updatedBy;
    /** เวลาที่สร้างรอบนี้ (ใช้เรียงประวัติ) */
    private Instant createdAt;
    private Instant updatedAt;

    public PayoutSchedule() {}

    public PayoutSchedule(PayoutFrequency frequency, Integer payoutDay, LocalTime payoutTime, String note,
                          LocalDateTime nextPayoutDate, boolean active, String updatedBy, Instant updatedAt) {
        this.frequency = frequency;
        this.payoutDay = payoutDay;
        this.payoutTime = payoutTime;
        this.note = note;
        this.nextPayoutDate = nextPayoutDate;
        this.active = active;
        this.updatedBy = updatedBy;
        this.createdAt = updatedAt;
        this.updatedAt = updatedAt;
    }

    public String getScheduleId() { return scheduleId; }
    public PayoutFrequency getFrequency() { return frequency; }
    /** วันโอน (ใส่ค่าเริ่มต้นให้ข้อมูลเก่า) */
    public Integer getPayoutDay() {
        if (frequency == PayoutFrequency.DAILY) return null;
        if (payoutDay != null) return payoutDay;
        return frequency == PayoutFrequency.WEEKLY ? DEFAULT_WEEKDAY : DEFAULT_MONTH_DAY;
    }
    public LocalTime getPayoutTime() { return payoutTime == null ? DEFAULT_TIME : payoutTime; }
    public String getNote() { return note; }
    public LocalDateTime getNextPayoutDate() { return nextPayoutDate; }
    public boolean isActive() { return active; }
    public String getUpdatedBy() { return updatedBy; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }

    public void deactivate(String by, Instant now) {
        this.active = false;
        this.updatedBy = by;
        this.updatedAt = now;
    }

    public void setNextPayoutDate(LocalDateTime nextPayoutDate) { this.nextPayoutDate = nextPayoutDate; }
}
