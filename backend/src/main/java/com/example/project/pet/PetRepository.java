package com.example.project.pet;

import org.springframework.data.mongodb.repository.MongoRepository;
import java.util.List;
import java.util.Optional;

public interface PetRepository extends MongoRepository<Pet, String> {
    List<Pet> findByOwnerIdAndDeletedAtIsNullOrderByCreatedAtDesc(String ownerId);
    Optional<Pet> findByIdAndDeletedAtIsNull(String id);
}
