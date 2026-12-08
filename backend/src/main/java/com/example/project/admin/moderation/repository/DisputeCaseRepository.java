package com.example.project.admin.moderation.repository;

import com.example.project.admin.moderation.model.DisputeCase;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface DisputeCaseRepository extends MongoRepository<DisputeCase, String> {
    Page<DisputeCase> findByReporterId(String reporterId, Pageable pageable);

    Page<DisputeCase> findByShopId(String shopId, Pageable pageable);
}
