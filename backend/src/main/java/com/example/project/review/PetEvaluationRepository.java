package com.example.project.review;

import java.util.List;
import java.util.Optional;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface PetEvaluationRepository extends MongoRepository<PetEvaluation, String> {
    Optional<PetEvaluation> findByBookingId(String bookingId);
    boolean existsByBookingId(String bookingId);
    List<PetEvaluation> findByPetIdOrderByCreatedAtDesc(String petId);
}
