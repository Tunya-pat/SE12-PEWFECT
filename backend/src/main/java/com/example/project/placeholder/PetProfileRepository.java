package com.example.project.placeholder;

import java.util.List;
import org.springframework.data.mongodb.repository.MongoRepository;

/** PLACEHOLDER — แทนด้วย repository ของทีมเจ้าของตารางเมื่อรวมโค้ด */
public interface PetProfileRepository extends MongoRepository<PetProfile, String> {
    // ใช้โดยหน้า "สัตว์เลี้ยงของฉัน" ของระบบประเมินสัตว์เลี้ยง
    List<PetProfile> findByOwnerId(String ownerId);
}
