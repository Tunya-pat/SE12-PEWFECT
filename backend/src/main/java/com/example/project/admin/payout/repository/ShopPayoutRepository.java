package com.example.project.admin.payout.repository;

import org.springframework.data.mongodb.repository.MongoRepository;
import com.example.project.admin.payout.model.ShopPayout;

public interface ShopPayoutRepository extends MongoRepository<ShopPayout, String> {}
