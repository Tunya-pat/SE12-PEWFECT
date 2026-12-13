package com.example.project.review;

import java.util.List;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface ContentReportRepository extends MongoRepository<ContentReport, String> {
    boolean existsByTargetTypeAndTargetIdAndStatus(ReportTarget targetType, String targetId, ReportStatus status);
    List<ContentReport> findByTargetTypeOrderByCreatedAtDesc(ReportTarget targetType);
    long countByTargetTypeAndStatus(ReportTarget targetType, ReportStatus status);
}
