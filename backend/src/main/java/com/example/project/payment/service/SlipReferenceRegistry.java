package com.example.project.payment.service;

import java.time.Instant;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.stereotype.Component;

/**
 * ทะเบียนเลขอ้างอิงธุรกรรมของสลิปที่ใช้ยืนยันการชำระไปแล้ว
 * ใช้เลขอ้างอิงเป็น _id → MongoDB การันตีว่าซ้ำไม่ได้ แม้มีสองคำขอพร้อมกัน
 */
@Component
public class SlipReferenceRegistry {
    @Document(collection = "slip_references")
    record SlipReference(@Id String transactionReference, String paymentId, String proofId, Instant claimedAt) {}

    private final MongoTemplate mongo;

    public SlipReferenceRegistry(MongoTemplate mongo) {
        this.mongo = mongo;
    }

    /** จองเลขอ้างอิงให้สลิปนี้ — false = เลขนี้ถูกใช้ไปแล้ว (สลิปซ้ำ) */
    public boolean claim(String transactionReference, String paymentId, String proofId, Instant now) {
        try {
            mongo.insert(new SlipReference(transactionReference, paymentId, proofId, now));
            return true;
        } catch (DuplicateKeyException e) {
            return false;
        }
    }

    public void release(String transactionReference) {
        mongo.remove(new org.springframework.data.mongodb.core.query.Query(
            org.springframework.data.mongodb.core.query.Criteria.where("_id").is(transactionReference)), SlipReference.class);
    }
}
