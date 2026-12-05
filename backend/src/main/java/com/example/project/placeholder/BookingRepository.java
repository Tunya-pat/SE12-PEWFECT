package com.example.project.placeholder;

import java.util.List;
import org.springframework.data.mongodb.repository.MongoRepository;

/** PLACEHOLDER — แทนด้วย repository ของทีมเจ้าของตารางเมื่อรวมโค้ด */
public interface BookingRepository extends MongoRepository<Booking, String> {
    List<Booking> findByCustomerId(String customerId);
    List<Booking> findByShopId(String shopId);
}
