package com.example.project.pet;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/** โปรไฟล์สัตว์เลี้ยง 1 ตัว (S3) */
@Document("pets")
public class Pet {
    @Id public String id;
    public String ownerId;        // อ้าง S1 User (ตอนนี้รับผ่าน parameter ชั่วคราว)
    public String name;
    public String species;        // เช่น dog, cat
    public String breed;
    public String sex;
    public LocalDate birthDate;   // เก็บวันเกิด ไม่เก็บอายุ เพราะอายุเปลี่ยนทุกวัน
    public BigDecimal weightKg;
    public String coatType;
    public String photoUrl;
    public Instant createdAt;
    public Instant updatedAt;
    public Instant deletedAt;     // มีค่า = ถูกลบแบบซ่อน (soft delete)
}
