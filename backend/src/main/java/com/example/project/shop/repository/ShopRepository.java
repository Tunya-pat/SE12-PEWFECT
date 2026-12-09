package com.example.project.shop.repository;

import com.example.project.shop.model.Shop;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

@Repository("s9ShopRepository")
public interface ShopRepository extends MongoRepository<Shop, Integer> {}
