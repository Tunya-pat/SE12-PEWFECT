package com.example.project.admin.support.repository;

import com.example.project.admin.support.model.PetIncident;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface PetIncidentRepository extends MongoRepository<PetIncident, String> {
    Page<PetIncident> findByTicketId(String ticketId, Pageable pageable);
}
