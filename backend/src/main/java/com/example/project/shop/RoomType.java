package com.example.project.shop;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * S9 — ประเภทห้องฝากเลี้ยง (เช่น ห้องมาตรฐาน 400 บาท/คืน)
 * ทีมจองคิวอ้างด้วย BookingItem.roomTypeId และ RoomNight.roomTypeId = id ของคลาสนี้
 * (ความจุรายคืนจริงเก็บที่ RoomNight ของทีมจองคิว ฟิลด์ roomCount ใช้เป็นค่าตั้งต้นตอนเปิดห้อง)
 */
@Document(collection = "room_types")
public class RoomType {
    @Id
    private String id;
    @Indexed
    private String shopId;
    @NotBlank @Size(max = 120)
    private String name;
    @Size(max = 500)
    private String description;
    @NotNull @DecimalMin("0")
    private BigDecimal pricePerNight;
    @Min(0)
    private int roomCount = 1;
    private boolean active = true;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getShopId() { return shopId; }
    public void setShopId(String shopId) { this.shopId = shopId; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public BigDecimal getPricePerNight() { return pricePerNight; }
    public void setPricePerNight(BigDecimal pricePerNight) { this.pricePerNight = pricePerNight; }
    public int getRoomCount() { return roomCount; }
    public void setRoomCount(int roomCount) { this.roomCount = roomCount; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
}
