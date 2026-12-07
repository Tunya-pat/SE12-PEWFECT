package com.example.project.placeholder;

import java.time.Instant;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/** PLACEHOLDER — ตาราง Booking ของทีมระบบจอง ทุกตารางของระบบเราอ้างถึงด้วย bookingId */
@Document(collection = "bookings")
public class Booking {
    @Id
    private String id;
    private String customerId;
    private String petId;
    private String shopId;
    private ServiceType serviceType;
    private Instant bookedFor;

    public Booking() {}

    public Booking(String customerId, String petId, String shopId, ServiceType serviceType, Instant bookedFor) {
        this.customerId = customerId;
        this.petId = petId;
        this.shopId = shopId;
        this.serviceType = serviceType;
        this.bookedFor = bookedFor;
    }

    public String getId() { return id; }
    public String getCustomerId() { return customerId; }
    public String getPetId() { return petId; }
    public String getShopId() { return shopId; }
    public ServiceType getServiceType() { return serviceType; }
    public Instant getBookedFor() { return bookedFor; }
}
