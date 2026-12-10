package com.example.project.shop;

import java.util.List;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface ServiceOfferingRepository extends MongoRepository<ServiceOffering, String> {
    List<ServiceOffering> findByShopId(String shopId);
    void deleteByShopId(String shopId);
}
