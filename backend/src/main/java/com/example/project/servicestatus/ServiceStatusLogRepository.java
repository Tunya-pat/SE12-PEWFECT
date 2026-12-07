package com.example.project.servicestatus;

import java.util.List;
import java.util.Optional;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface ServiceStatusLogRepository extends MongoRepository<ServiceStatusLog, String> {
    List<ServiceStatusLog> findByBookingIdOrderByUpdatedAtAsc(String bookingId);
    Optional<ServiceStatusLog> findFirstByBookingIdOrderByUpdatedAtDesc(String bookingId);
}
