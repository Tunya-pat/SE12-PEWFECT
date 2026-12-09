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
 * S9 — บริการอาบน้ำ/ตัดขนที่ร้านเปิดให้จอง (เช่น อาบน้ำ 300 บาท)
 * ทีมจองคิวอ้างด้วย BookingItem.serviceId = id ของคลาสนี้ และ TimeSlot.serviceId
 */
@Document(collection = "shop_services")
public class ServiceOffering {
    @Id
    private String id;
    @Indexed
    private String shopId;
    @NotBlank @Size(max = 120)
    private String name;
    @Size(max = 500)
    private String description;
    @NotNull @DecimalMin("0")
    private BigDecimal price;
    @Min(0)
    private int durationMinutes = 60;
    private boolean active = true;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getShopId() { return shopId; }
    public void setShopId(String shopId) { this.shopId = shopId; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public BigDecimal getPrice() { return price; }
    public void setPrice(BigDecimal price) { this.price = price; }
    public int getDurationMinutes() { return durationMinutes; }
    public void setDurationMinutes(int durationMinutes) { this.durationMinutes = durationMinutes; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
}
