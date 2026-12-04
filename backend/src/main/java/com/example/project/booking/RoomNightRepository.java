package com.example.project.booking;

import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;
import java.util.List;

public interface RoomNightRepository extends MongoRepository<RoomNight, String> {
    // from รวม, to ไม่รวม (คืนสุดท้ายคือก่อนวันออก 1 วัน) เทียบ String ISO ได้เพราะเรียงตามวันที่
    @Query(value = "{ 'roomTypeId': ?0, 'date': { $gte: ?1, $lt: ?2 } }", sort = "{ 'date': 1 }")
    List<RoomNight> findNights(String roomTypeId, String from, String to);

    boolean existsByRoomTypeIdAndDate(String roomTypeId, String date);
}