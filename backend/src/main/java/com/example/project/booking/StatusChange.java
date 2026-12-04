package com.example.project.booking;

import java.time.Instant;

/** ประวัติการเปลี่ยนสถานะ (BookingStatusHistory) ฝังอยู่ใน Booking */
public class StatusChange {
    public BookingStatus fromStatus;
    public BookingStatus toStatus;
    public String changedBy;
    public String reason;
    public Instant changedAt = Instant.now();

    public StatusChange() {}
    public StatusChange(BookingStatus from, BookingStatus to, String by, String reason) {
        this.fromStatus = from; this.toStatus = to; this.changedBy = by; this.reason = reason;
    }
}