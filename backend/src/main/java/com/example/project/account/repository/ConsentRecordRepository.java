package com.example.project.account.repository;

import com.example.project.account.model.ConsentRecord;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface ConsentRecordRepository extends MongoRepository<ConsentRecord, String> {
    Page<ConsentRecord> findByUserId(String userId, Pageable pageable);
}
