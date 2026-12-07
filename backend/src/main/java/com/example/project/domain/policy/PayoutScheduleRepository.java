package com.example.project.domain.policy;

import java.util.List;
import java.util.Optional;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface PayoutScheduleRepository extends MongoRepository<PayoutSchedule, String> {
    Optional<PayoutSchedule> findFirstByActiveTrueOrderByCreatedAtDesc();
    List<PayoutSchedule> findByActiveTrue();
    List<PayoutSchedule> findAllByOrderByCreatedAtDesc();
}
