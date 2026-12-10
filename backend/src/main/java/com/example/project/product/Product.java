package com.example.project.product;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

/** S9 ระบบสินค้าและผลิตภัณฑ์สัตว์เลี้ยงหน้าร้าน — สินค้า 1 รายการของร้าน (collection shop_products) */
@Document(collection = "shop_products")
public class Product {
    @Id
    private String id;
    @Indexed
    @NotBlank
    private String shopId;
    @NotBlank @Size(max = 160)
    private String name;
    @NotNull
    private Category category;
    @NotNull
    private PetType petType;
    @NotNull @DecimalMin("0")
    private BigDecimal price;
    @PositiveOrZero
    private int stock;
    @Size(max = 1000)
    private String description;
    private String imageUrl;
    /** false = ซ่อนจากหน้าร้าน (ยังเห็นในหน้าจัดการ) */
    private boolean active = true;
    private Instant createdAt;

    public enum Category { FOOD, TOY, ACCESSORY, GROOMING, HEALTH }

    /** ตรงกับสายพันธุ์/ชนิดสัตว์ที่ Pet Profile ใช้ (สุนัข/แมว/อื่น ๆ) */
    public enum PetType { DOG, CAT, OTHER }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getShopId() { return shopId; }
    public void setShopId(String shopId) { this.shopId = shopId; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public Category getCategory() { return category; }
    public void setCategory(Category category) { this.category = category; }
    public PetType getPetType() { return petType; }
    public void setPetType(PetType petType) { this.petType = petType; }
    public BigDecimal getPrice() { return price; }
    public void setPrice(BigDecimal price) { this.price = price; }
    public int getStock() { return stock; }
    public void setStock(int stock) { this.stock = stock; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getImageUrl() { return imageUrl; }
    public void setImageUrl(String imageUrl) { this.imageUrl = imageUrl; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
