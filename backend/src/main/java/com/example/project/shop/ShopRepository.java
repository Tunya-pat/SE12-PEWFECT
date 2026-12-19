package com.example.project.shop;

import java.util.Optional;
import org.springframework.data.mongodb.repository.MongoRepository;

/** S9 — repository ของ Shop ตัวจริง (แทน placeholder.ShopRepository) */
public interface ShopRepository extends MongoRepository<Shop, String> {
    Optional<Shop> findFirstByOwnerIdOrderByCreatedAtAscIdAsc(String ownerId);
}
