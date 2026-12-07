package com.example.project.account.repository;

import com.example.project.account.model.OTPVerification;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface OTPVerificationRepository extends MongoRepository<OTPVerification, String> {
    Page<OTPVerification> findByUserId(String userId, Pageable pageable);
}
