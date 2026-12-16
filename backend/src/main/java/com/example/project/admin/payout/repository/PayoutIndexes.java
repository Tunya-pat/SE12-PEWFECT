package com.example.project.admin.payout.repository;

import org.bson.Document;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.data.mongodb.core.index.PartialIndexFilter;
import org.springframework.stereotype.Component;
import com.example.project.admin.payout.model.ShopPayout;

@Component
public class PayoutIndexes {
    private final MongoTemplate mongo;

    public PayoutIndexes(MongoTemplate mongo) {
        this.mongo = mongo;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void ensure() {
        var ops = mongo.indexOps(ShopPayout.class);
        ops.createIndex(new Index().on("shopId", Sort.Direction.ASC).on("createdAt", Sort.Direction.DESC).named("shop_createdAt"));
        ops.createIndex(new Index().on("status", Sort.Direction.ASC).on("createdAt", Sort.Direction.DESC).named("status_createdAt"));
        // ด่านสุดท้าย: Payment หนึ่งรายการอยู่ได้ใน payout เดียว
        ops.createIndex(new Index().on("items.paymentId", Sort.Direction.ASC).unique().named("one_payout_per_payment"));
        // เลขอ้างอิงการโอนห้ามซ้ำ (เฉพาะรอบที่มีเลขแล้ว)
        ops.createIndex(new Index().on("transferReference", Sort.Direction.ASC).unique()
            .partial(PartialIndexFilter.of(new Document("transferReference", new Document("$type", "string"))))
            .named("unique_transfer_reference"));
    }
}
