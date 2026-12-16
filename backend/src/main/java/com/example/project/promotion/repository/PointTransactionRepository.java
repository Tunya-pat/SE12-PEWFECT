package com.example.project.promotion.repository;

import java.util.List;
import java.util.Optional;
import org.springframework.data.mongodb.repository.MongoRepository;
import com.example.project.promotion.model.PointTransaction;
import com.example.project.promotion.model.TransactionType;

public interface PointTransactionRepository extends MongoRepository<PointTransaction, String> {
    List<PointTransaction> findByLoyaltyAccountId(String loyaltyAccountId);

    List<PointTransaction> findByRuleId(String ruleId);

    Optional<PointTransaction> findByBookingIdAndTransactionType(String bookingId, TransactionType transactionType);
}
