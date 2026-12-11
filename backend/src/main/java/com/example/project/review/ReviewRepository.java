package com.example.project.review;

import java.util.List;
import java.util.Optional;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface ReviewRepository extends MongoRepository<Review, String> {
    Optional<Review> findByBookingId(String bookingId);
    boolean existsByBookingId(String bookingId);
    List<Review> findByShopId(String shopId);
    List<Review> findByShopIdOrderByCreatedAtDesc(String shopId);
}
