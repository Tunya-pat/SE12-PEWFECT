package com.example.project.promotion.model;

import java.time.LocalDateTime;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * บัญชีแต้มของลูกค้า (collection: loyalty_accounts) — 1 ลูกค้า : 1 บัญชี
 *
 * @param pointsBalance แต้มคงเหลือ (= ผลรวม points ของ PointTransaction ในบัญชีนี้)
 */
@Document(collection = "loyalty_accounts")
public record LoyaltyAccount(
        @Id String loyaltyAccountId,
        int pointsBalance,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        String customerId
) {
    public LoyaltyAccount withBalance(int balance, LocalDateTime now) {
        return new LoyaltyAccount(loyaltyAccountId, balance, createdAt, now, customerId);
    }
}
