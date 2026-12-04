package com.example.project.booking;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Document("bookings")
public class Booking {
    @Id public String id;
    public String userId;         // อ้าง S1 User
    public String shopId;         // อ้าง S9 Shop
    public BookingStatus status = BookingStatus.PENDING;
    public BigDecimal totalPrice = BigDecimal.ZERO;
    public String note;
    public String rejectReason;
    public String cancelReason;
    public Instant cancelledAt;
    public Instant createdAt;
    public Instant updatedAt;
    public List<BookingItem> items = new ArrayList<>();
    public List<StatusChange> history = new ArrayList<>();
}