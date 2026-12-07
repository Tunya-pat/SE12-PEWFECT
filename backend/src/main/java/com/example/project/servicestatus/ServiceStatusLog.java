package com.example.project.servicestatus;

import java.time.Instant;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

/** ตาราง Service_Status_Log — 1 เอกสารต่อการเปลี่ยนสถานะ 1 ครั้ง สถานะปัจจุบัน = เอกสารล่าสุดของ booking */
@Document(collection = "service_status_logs")
public class ServiceStatusLog {
    @Id
    private String id;              // status_id
    @Indexed
    private String bookingId;       // FK → bookings (PLACEHOLDER)
    private ServiceStatus statusName;
    private Instant updatedAt;

    public ServiceStatusLog() {}

    public ServiceStatusLog(String bookingId, ServiceStatus statusName, Instant updatedAt) {
        this.bookingId = bookingId;
        this.statusName = statusName;
        this.updatedAt = updatedAt;
    }

    public String getId() { return id; }
    public String getBookingId() { return bookingId; }
    public ServiceStatus getStatusName() { return statusName; }
    public String getStatusLabel() { return statusName.getLabel(); }
    public Instant getUpdatedAt() { return updatedAt; }
}
