package com.example.project.domain.payment;

import java.util.List;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface PaymentRepository extends MongoRepository<Payment, String> {
    List<Payment> findByBookingIdOrderByCreatedAtAsc(String bookingId);
    List<Payment> findByCustomerIdOrderByUpdatedAtDesc(String customerId);
    List<Payment> findByShopIdOrderByCreatedAtAsc(String shopId);
}
