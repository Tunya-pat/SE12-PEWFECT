package com.example.project.review;

import org.springframework.data.mongodb.repository.MongoRepository;

public interface ShopRatingRepository extends MongoRepository<ShopRating, String> {}
