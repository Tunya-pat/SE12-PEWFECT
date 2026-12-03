package com.example.project.booking;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import java.time.Instant;

@Document("notifications")
public class Notification {
    @Id public String id;
    public String userId;
    public String bookingId;
    public String message;
    public boolean read = false;
    public Instant createdAt = Instant.now();

    public Notification() {}
    public Notification(String userId, String bookingId, String message) {
        this.userId = userId; this.bookingId = bookingId; this.message = message;
    }
}