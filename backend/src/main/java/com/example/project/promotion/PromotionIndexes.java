package com.example.project.promotion;

import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.stereotype.Component;
import com.example.project.promotion.model.LoyaltyAccount;
import com.example.project.promotion.model.LoyaltyRule;
import com.example.project.promotion.model.PointTransaction;
import com.example.project.promotion.model.Promotion;
import com.example.project.promotion.model.PromotionUsage;

/**
 * สร้าง index ของระบบโปรโมชั่นและแต้มสะสมตอนเริ่มระบบ (ถ้ามีอยู่แล้ว MongoDB จะข้ามให้เอง)
 * เป็นตัวกันข้อมูลผิดชั้นสุดท้าย: โค้ดไม่ซ้ำ, 1 การจองใช้โปรได้ 1 ครั้ง, ได้/ใช้แต้มได้ครั้งเดียวต่อการจอง
 */
@Component
public class PromotionIndexes {
    private final MongoTemplate mongo;

    public PromotionIndexes(MongoTemplate mongo) {
        this.mongo = mongo;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void create() {
        var promotions = mongo.indexOps(Promotion.class);
        promotions.createIndex(new Index().on("code", Sort.Direction.ASC).unique().named("uk_code"));
        promotions.createIndex(new Index().on("shopId", Sort.Direction.ASC).named("shopId"));

        var usages = mongo.indexOps(PromotionUsage.class);
        usages.createIndex(new Index().on("promotionId", Sort.Direction.ASC).named("promotionId"));
        usages.createIndex(new Index().on("bookingId", Sort.Direction.ASC).unique().named("uk_booking"));

        mongo.indexOps(LoyaltyRule.class).createIndex(new Index().on("status", Sort.Direction.ASC).named("status"));
        mongo.indexOps(LoyaltyAccount.class).createIndex(new Index().on("customerId", Sort.Direction.ASC).unique().named("uk_customer"));

        var transactions = mongo.indexOps(PointTransaction.class);
        transactions.createIndex(new Index().on("loyaltyAccountId", Sort.Direction.ASC).named("loyaltyAccountId"));
        transactions.createIndex(new Index().on("ruleId", Sort.Direction.ASC).named("ruleId"));
        transactions.createIndex(new Index().on("bookingId", Sort.Direction.ASC).on("transactionType", Sort.Direction.ASC)
                .unique().named("uk_booking_type"));
    }
}
