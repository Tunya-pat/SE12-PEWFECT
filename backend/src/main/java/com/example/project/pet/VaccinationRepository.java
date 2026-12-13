package com.example.project.pet;

import org.springframework.data.mongodb.repository.MongoRepository;
import java.util.List;

public interface VaccinationRepository extends MongoRepository<Vaccination, String> {
    List<Vaccination> findByPetIdOrderByGivenAtDesc(String petId);
}
