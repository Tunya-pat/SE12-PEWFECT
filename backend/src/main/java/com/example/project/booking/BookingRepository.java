package com.example.project.booking;

import org.springframework.data.mongodb.repository.MongoRepository;
import java.util.List;

public interface BookingRepository extends MongoRepository<Booking, String> {
    List<Booking> findByUserIdOrderByCreatedAtDesc(String userId);
    // ใช้โดยระบบติดตามสถานะ/แชท
    List<Booking> findByUserId(String userId);
    List<Booking> findByShopId(String shopId);
}