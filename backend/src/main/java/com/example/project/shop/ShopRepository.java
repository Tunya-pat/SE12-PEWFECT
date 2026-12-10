package com.example.project.shop;

import org.springframework.data.mongodb.repository.MongoRepository;

/** S9 — repository ของ Shop ตัวจริง (แทน placeholder.ShopRepository) */
public interface ShopRepository extends MongoRepository<Shop, String> {}
