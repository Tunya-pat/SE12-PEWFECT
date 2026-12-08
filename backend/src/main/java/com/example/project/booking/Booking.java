package com.example.project.booking;

import com.example.project.placeholder.ServiceType;
import com.fasterxml.jackson.annotation.JsonIgnore;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Transient;
import org.springframework.data.mongodb.core.mapping.Document;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Document("bookings")
public class Booking {
    @Id public String id;
    public String userId;         // อ้าง S1 User
    public String shopId;         // อ้าง S9 Shop
    public BookingStatus status = BookingStatus.PENDING;
    public BigDecimal totalPrice = BigDecimal.ZERO;
    public String note;
    public String rejectReason;
    public String cancelReason;
    public Instant cancelledAt;
    public Instant createdAt;
    public Instant updatedAt;
    public List<BookingItem> items = new ArrayList<>();
    public List<StatusChange> history = new ArrayList<>();

    // ---- ตัวช่วยสำหรับระบบติดตามสถานะ/ไดอารี่/แชท (ไม่บันทึกลงฐานข้อมูล และไม่ส่งออกใน JSON) ----
    // ใช้สัตว์เลี้ยงตัวแรกในใบจองเป็นตัวแทนของการจองนั้น

    // getId/getShopId ตรงกับฟิลด์จริง จึงห้ามใส่ @JsonIgnore/@Transient (จะทำให้ฟิลด์หายจาก JSON และฐานข้อมูล)
    public String getId() { return id; }
    @JsonIgnore @Transient public String getCustomerId() { return userId; }
    public String getShopId() { return shopId; }

    @JsonIgnore @Transient public String getPetId() {
        return items.isEmpty() ? null : items.get(0).petId;
    }

    @JsonIgnore @Transient public ServiceType getServiceType() {
        if (items.isEmpty()) return null;
        return "boarding".equals(items.get(0).bookingType) ? ServiceType.BOARDING : ServiceType.GROOMING;
    }

    /** เวลาที่ใช้บริการ: เวลาเริ่มคิว (อาบน้ำ) หรือวันเช็คอิน (ฝากเลี้ยง) ถ้าไม่มีใช้เวลาที่สร้างใบจอง */
    @JsonIgnore @Transient public Instant getBookedFor() {
        if (!items.isEmpty()) {
            BookingItem first = items.get(0);
            if (first.startAt != null) return first.startAt;
            if (first.checkIn != null) return java.time.LocalDate.parse(first.checkIn).atStartOfDay(java.time.ZoneId.of("Asia/Bangkok")).toInstant();
        }
        return createdAt;
    }
}
