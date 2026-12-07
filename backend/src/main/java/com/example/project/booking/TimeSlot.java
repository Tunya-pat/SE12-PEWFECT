package com.example.project.booking;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import java.time.Instant;

@Document("time_slots")
public class TimeSlot {
    @Id public String id;
    public String shopId;
    public String serviceId;
    public Instant startAt;
    public Instant endAt;
    public int capacity;      // รับได้กี่คิว
    public int available;     // เหลือกี่คิว (ลดแบบ atomic ตอนจอง)
    public boolean open = true;
}