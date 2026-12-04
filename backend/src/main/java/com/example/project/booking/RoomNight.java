package com.example.project.booking;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/** ความจุห้องฝากเลี้ยง 1 ประเภท ในคืนหนึ่ง (1 เอกสาร = 1 ประเภทห้อง x 1 คืน) */
@Document("room_nights")
public class RoomNight {
    @Id public String id;
    public String shopId;
    public String roomTypeId;   // อ้าง S9 RoomType
    public String date;         // คืนที่เริ่มในวันนี้ รูปแบบ yyyy-MM-dd
    public int capacity;        // มีกี่ห้อง
    public int available;       // เหลือกี่ห้อง (ลดแบบ atomic ตอนจอง)
}