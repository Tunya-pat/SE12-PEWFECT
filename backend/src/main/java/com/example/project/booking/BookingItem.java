package com.example.project.booking;

import java.math.BigDecimal;
import java.time.Instant;

/** รายการในใบจอง 1 รายการ = สัตว์ 1 ตัว + บริการ/ห้อง 1 อย่าง (ฝังอยู่ใน Booking) */
public class BookingItem {
    public String petId;          // อ้าง S3 Pet
    public String bookingType;    // "grooming" หรือ "boarding"
    public String serviceId;      // ใช้เมื่ออาบน้ำ/ตัดขน (อ้าง S9)
    public String timeSlotId;     // ใช้เมื่ออาบน้ำ/ตัดขน
    public String roomTypeId;     // ใช้เมื่อฝากเลี้ยง (อ้าง S9)
    public String checkIn;    // yyyy-MM-dd ใช้เมื่อฝากเลี้ยง
    public String checkOut;
    public Instant startAt;
    public Instant endAt;
    public BigDecimal unitPrice;  // ราคา ณ วันที่จอง
}