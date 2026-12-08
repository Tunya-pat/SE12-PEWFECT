package com.example.project.admin.moderation.repository;

import com.example.project.admin.moderation.model.ReviewReport;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface ReviewReportRepository extends MongoRepository<ReviewReport, String> {
    Page<ReviewReport> findByReviewId(String reviewId, Pageable pageable);
}
