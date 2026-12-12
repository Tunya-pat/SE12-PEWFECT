package com.example.project.pet;

import org.springframework.data.mongodb.repository.MongoRepository;
import java.util.List;

public interface PetNoteRepository extends MongoRepository<PetNote, String> {
    List<PetNote> findByPetIdOrderByCreatedAtDesc(String petId);
}
