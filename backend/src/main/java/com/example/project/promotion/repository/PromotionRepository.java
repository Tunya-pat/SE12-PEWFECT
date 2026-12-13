package com.example.project.promotion.repository;

import java.util.List;
import java.util.Optional;
import org.springframework.data.mongodb.repository.MongoRepository;
import com.example.project.promotion.model.Promotion;

public interface PromotionRepository extends MongoRepository<Promotion, String> {
    List<Promotion> findByShopId(String shopId);

    /** โค้ดเก็บเป็นตัวพิมพ์ใหญ่ — ส่ง Promotion.normalizeCode(...) มา */
    Optional<Promotion> findByCode(String code);
}
