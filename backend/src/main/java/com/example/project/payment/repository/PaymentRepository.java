package com.example.project.payment.repository;

import java.util.List;
import org.springframework.data.mongodb.repository.MongoRepository;
import com.example.project.payment.model.Payment;

public interface PaymentRepository extends MongoRepository<Payment, String> {
    List<Payment> findByBookingIdOrderByCreatedAtAsc(String bookingId);
    List<Payment> findByCustomerIdOrderByUpdatedAtDesc(String customerId);
    List<Payment> findByShopIdOrderByCreatedAtAsc(String shopId);
}
