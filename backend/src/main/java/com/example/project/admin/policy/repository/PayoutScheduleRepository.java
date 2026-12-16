package com.example.project.admin.policy.repository;

import java.util.List;
import java.util.Optional;
import org.springframework.data.mongodb.repository.MongoRepository;
import com.example.project.admin.policy.model.PayoutSchedule;

public interface PayoutScheduleRepository extends MongoRepository<PayoutSchedule, String> {
    Optional<PayoutSchedule> findFirstByActiveTrueOrderByCreatedAtDesc();
    List<PayoutSchedule> findByActiveTrue();
    List<PayoutSchedule> findAllByOrderByCreatedAtDesc();
}
