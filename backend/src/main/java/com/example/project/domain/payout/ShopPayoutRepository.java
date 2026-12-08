package com.example.project.domain.payout;

import org.springframework.data.mongodb.repository.MongoRepository;

public interface ShopPayoutRepository extends MongoRepository<ShopPayout, String> {}
