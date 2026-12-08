package com.example.project.admin.verification.repository;

import com.example.project.admin.verification.model.ShopVerification;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface ShopVerificationRepository extends MongoRepository<ShopVerification, String> {
    Page<ShopVerification> findByShopId(String shopId, Pageable pageable);
}
