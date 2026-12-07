package com.example.project;

import java.time.Instant;
import com.example.project.booking.Booking;
import com.example.project.booking.BookingItem;
import com.example.project.placeholder.ServiceType;

/** สร้าง Booking (คลาสจริงของทีมระบบจอง) สำหรับใช้ในเทส: สัตว์ 1 ตัว บริการ 1 อย่าง */
public final class TestBookings {
    private TestBookings() {}

    public static Booking of(String customerId, String petId, String shopId, ServiceType type, Instant when) {
        BookingItem item = new BookingItem();
        item.petId = petId;
        item.bookingType = type == ServiceType.BOARDING ? "boarding" : "grooming";
        item.startAt = when;
        Booking b = new Booking();
        b.userId = customerId;
        b.shopId = shopId;
        b.createdAt = when;
        b.items.add(item);
        return b;
    }
}
