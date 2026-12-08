package com.example.project.admin.support.repository;

import com.example.project.admin.support.model.TicketMessage;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface TicketMessageRepository extends MongoRepository<TicketMessage, String> {
    Page<TicketMessage> findByTicketId(String ticketId, Pageable pageable);
}
