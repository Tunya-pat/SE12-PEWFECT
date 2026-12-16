package com.example.project.promotion.repository;

import java.util.Optional;
import org.springframework.data.mongodb.repository.MongoRepository;
import com.example.project.promotion.model.LoyaltyAccount;

public interface LoyaltyAccountRepository extends MongoRepository<LoyaltyAccount, String> {
    Optional<LoyaltyAccount> findByCustomerId(String customerId);
}
