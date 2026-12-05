package com.example.project.diary;

import java.util.List;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface DiaryUpdateRepository extends MongoRepository<DiaryUpdate, String> {
    List<DiaryUpdate> findByBookingIdOrderByCreatedAtDesc(String bookingId);
}
