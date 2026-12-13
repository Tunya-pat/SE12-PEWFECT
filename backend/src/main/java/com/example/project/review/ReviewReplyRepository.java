package com.example.project.review;

import java.util.Optional;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface ReviewReplyRepository extends MongoRepository<ReviewReply, String> {
    Optional<ReviewReply> findByReviewId(String reviewId);
    boolean existsByReviewId(String reviewId);
}
