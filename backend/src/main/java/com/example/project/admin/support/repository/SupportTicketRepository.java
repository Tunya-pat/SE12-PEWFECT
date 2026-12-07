package com.example.project.admin.support.repository;

import com.example.project.admin.support.model.SupportTicket;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface SupportTicketRepository extends MongoRepository<SupportTicket, String> {
    Page<SupportTicket> findByCreatedBy(String createdBy, Pageable pageable);

    Page<SupportTicket> findByAssignedTo(String assignedTo, Pageable pageable);
}
