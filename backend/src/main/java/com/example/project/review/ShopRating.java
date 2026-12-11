package com.example.project.review;

import java.time.Instant;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/** คะแนนเฉลี่ยของร้าน คำนวณใหม่ทุกครั้งที่มีรีวิวใหม่ (ขั้น 3.6–3.7 ใน sequence diagram) */
@Document(collection = "shop_ratings")
public class ShopRating {
    @Id
    private String shopId;
    private double averageRating;   // ทศนิยม 1 ตำแหน่ง, 0 = ยังไม่มีรีวิว
    private int reviewCount;
    private Instant updatedAt;

    public ShopRating() {}

    public ShopRating(String shopId, double averageRating, int reviewCount, Instant updatedAt) {
        this.shopId = shopId;
        this.averageRating = averageRating;
        this.reviewCount = reviewCount;
        this.updatedAt = updatedAt;
    }

    public String getShopId() { return shopId; }
    public double getAverageRating() { return averageRating; }
    public int getReviewCount() { return reviewCount; }
    public Instant getUpdatedAt() { return updatedAt; }
}
