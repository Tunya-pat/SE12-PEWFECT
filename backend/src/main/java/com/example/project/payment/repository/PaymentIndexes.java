package com.example.project.payment.repository;

import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.data.mongodb.core.index.PartialIndexFilter;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.stereotype.Component;
import com.example.project.payment.model.Payment;

/** สร้าง index ของ collection payments ตอนเริ่มระบบ (ถ้ามีอยู่แล้ว MongoDB จะข้ามให้เอง) */
@Component
public class PaymentIndexes {
    private final MongoTemplate mongo;

    public PaymentIndexes(MongoTemplate mongo) {
        this.mongo = mongo;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void create() {
        var ops = mongo.indexOps(Payment.class);
        ops.createIndex(new Index().on("bookingId", Sort.Direction.ASC).named("bookingId"));
        ops.createIndex(new Index().on("customerId", Sort.Direction.ASC).on("updatedAt", Sort.Direction.DESC).named("customer_updated"));
        ops.createIndex(new Index().on("shopId", Sort.Direction.ASC).on("status", Sort.Direction.ASC).named("shop_status"));
        // หายอดที่ยืนยันแล้วแต่ยังไม่ได้จ่ายร้าน (ใช้ตอนเตรียมรายการจ่ายเงิน)
        ops.createIndex(new Index().on("status", Sort.Direction.ASC).on("confirmedAt", Sort.Direction.ASC).named("status_confirmedAt"));
        // การจองหนึ่งมีงวดที่รอตรวจได้ครั้งละ 1 งวด (กันกดส่งสลิปซ้ำพร้อมกัน)
        ops.createIndex(new Index().on("openBookingId", Sort.Direction.ASC).unique()
            .partial(PartialIndexFilter.of(Criteria.where("openBookingId").exists(true))).named("one_open_payment_per_booking"));
    }
}
