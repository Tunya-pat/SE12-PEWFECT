package com.example.project.account.repository;

import com.example.project.account.model.PasswordReset;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface PasswordResetRepository extends MongoRepository<PasswordReset, String> {
    Page<PasswordReset> findByUserId(String userId, Pageable pageable);
}
