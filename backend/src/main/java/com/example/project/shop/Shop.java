package com.example.project.shop;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import org.bson.types.ObjectId;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.FieldType;
import org.springframework.data.mongodb.core.mapping.MongoId;

/**
 * S9 ระบบจัดการร้านค้า — ตาราง Shop ตัวจริง (แทน placeholder.Shop เดิม)
 * ทีมอื่นอ้างด้วย shopId (Booking, Chat, ServiceStatus) และอ่านชื่อร้านด้วย getId()/getName()
 * ห้ามเปลี่ยนชื่อสองเมธอดนี้ และห้ามเปลี่ยนชื่อ collection "shops"
 */
@Document(collection = "shops")
public class Shop {
    @MongoId(FieldType.STRING)
    private String id;
    @NotBlank @Size(max = 120)
    private String name;
    @Size(max = 1000)
    private String description;
    @NotBlank @Size(max = 300)
    private String address;
    @Size(max = 40)
    private String phone;
    @Size(max = 120)
    private String openingHours;
    private String category;
    private Integer maxQueue;
    private String openTime;
    private String endTime;
    /** ลิงก์รูปปกร้าน (ไม่บังคับ) ถ้าว่างหน้าเว็บจะแสดงปกไล่สีแทน */
    @Size(max = 500)
    private String imageUrl;
    private Status status = Status.OPEN;
    /** เจ้าของร้าน (อ้าง S1 User) ยังไม่ใช้จนกว่าจะมีระบบ login */
    private String ownerId;
    private Instant createdAt;

    public enum Status { OPEN, CLOSED }

    public Shop() {}

    /** ให้โค้ดที่เคยใช้ placeholder.Shop (DemoDataSeeder) คอมไพล์ได้โดยแก้แค่ import */
    public Shop(String name) { this.name = name; }

    static String newId() { return new ObjectId().toHexString(); }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getAddress() { return address; }
    public void setAddress(String address) { this.address = address; }
    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }
    public String getOpeningHours() { return openingHours; }
    public void setOpeningHours(String openingHours) { this.openingHours = openingHours; }
    public String getCategory() { return category; }
    public Integer getMaxQueue() { return maxQueue; }
    public String getOpenTime() { return openTime; }
    public String getEndTime() { return endTime; }
    public String getImageUrl() { return imageUrl; }
    public void setImageUrl(String imageUrl) { this.imageUrl = imageUrl; }
    public Status getStatus() { return status; }
    public void setStatus(Status status) { this.status = status; }
    public String getOwnerId() { return ownerId; }
    public void setOwnerId(String ownerId) { this.ownerId = ownerId; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
