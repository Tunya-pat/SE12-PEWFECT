package com.example.project.promotion.repository;

import java.util.List;
import java.util.Optional;
import org.springframework.data.mongodb.repository.MongoRepository;
import com.example.project.promotion.model.PromotionUsage;

public interface PromotionUsageRepository extends MongoRepository<PromotionUsage, String> {
    List<PromotionUsage> findByPromotionId(String promotionId);

    Optional<PromotionUsage> findByBookingId(String bookingId);
}
