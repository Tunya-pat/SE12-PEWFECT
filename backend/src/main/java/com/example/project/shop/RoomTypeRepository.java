package com.example.project.shop;

import java.util.List;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface RoomTypeRepository extends MongoRepository<RoomType, String> {
    List<RoomType> findByShopId(String shopId);
    void deleteByShopId(String shopId);
}
