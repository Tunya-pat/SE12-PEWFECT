package com.example.project.booking;

import org.springframework.data.mongodb.repository.MongoRepository;
import java.util.List;

public interface TimeSlotRepository extends MongoRepository<TimeSlot, String> {
    List<TimeSlot> findByShopIdAndServiceIdAndOpenTrueAndAvailableGreaterThanOrderByStartAt(
            String shopId, String serviceId, int minAvailable);
}