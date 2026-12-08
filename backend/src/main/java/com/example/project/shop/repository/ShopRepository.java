package com.example.project.shop.repository;

import com.example.project.shop.model.Shop;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface ShopRepository extends MongoRepository<Shop, Integer> {}
