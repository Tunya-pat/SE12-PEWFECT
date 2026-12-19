package com.example.project.promotion.repository;

import java.util.List;
import org.springframework.data.mongodb.repository.MongoRepository;
import com.example.project.promotion.model.LoyaltyRule;
import com.example.project.promotion.model.LoyaltyRuleStatus;

public interface LoyaltyRuleRepository extends MongoRepository<LoyaltyRule, String> {
    List<LoyaltyRule> findByStatus(LoyaltyRuleStatus status);
}
