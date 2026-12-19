package com.example.project.servicestatus;

import java.time.Instant;
import java.util.List;

/** ข้อมูลการจองที่หน้าติดตามสถานะใช้ (รวมชื่อจากตาราง placeholder + สถานะล่าสุด) */
public record BookingSummary(
        String bookingId,
        String serviceType,
        /** ชื่อบริการที่จองจริง เช่น "อาบน้ำ", "อาบน้ำ + ตัดขน", "ฝากเลี้ยง" */
        String serviceLabel,
        /** สถานะใบจองของระบบจอง (PENDING/CONFIRMED/.../CANCELLED/REJECTED) */
        String bookingStatus,
        String petName,
        String petSpecies,
        String customerId,
        String customerName,
        String shopId,
        String shopName,
        Instant bookedFor,
        ServiceStatus currentStatus,
        String currentStatusLabel,
        Instant statusUpdatedAt,
        ServiceStatus nextStatus,
        String nextStatusLabel,
        List<StepView> steps) {

    public record StepView(ServiceStatus status, String label) {}
}
