package com.example.project.placeholder;

import com.example.project.booking.Booking;
import com.example.project.booking.BookingItem;
import com.example.project.booking.BookingRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

/**
 * PLACEHOLDER — ใส่ข้อมูลตัวอย่าง (ลูกค้า พนักงาน สัตว์เลี้ยง ร้าน การจอง) ตอนเปิด Backend
 * เฉพาะเมื่อ collection users ยังว่าง (การจองใช้คลาส Booking จริงของทีมระบบจอง) เพื่อให้ทดลองระบบไดอารี่ได้ก่อนรวมกับทีมอื่น
 * ลบไฟล์นี้เมื่อมีระบบสมาชิก/ร้าน/การจองจริงแล้ว
 */
@Component
public class DemoDataSeeder implements CommandLineRunner {
    private final UserRepository users;
    private final PetProfileRepository pets;
    private final ShopRepository shops;
    private final BookingRepository bookings;

    public DemoDataSeeder(UserRepository users, PetProfileRepository pets, ShopRepository shops, BookingRepository bookings) {
        this.users = users;
        this.pets = pets;
        this.shops = shops;
        this.bookings = bookings;
    }

    @Override
    public void run(String... args) {
        if (users.count() > 0) return;

        Shop shop = shops.save(new Shop("ร้านอาบน้ำน้องหมา Pewfect สาขา มทส."));
        User customer = users.save(new User("คุณมานี (ลูกค้าตัวอย่าง)", UserRole.CUSTOMER, null));
        users.save(new User("พนักงานน้ำฝน (พนักงานตัวอย่าง)", UserRole.STAFF, shop.getId()));

        PetProfile dog = pets.save(new PetProfile("ถั่วเหลือง", "สุนัข", customer.getId()));
        PetProfile cat = pets.save(new PetProfile("ส้มโอ", "แมว", customer.getId()));

        Instant today = Instant.now().truncatedTo(ChronoUnit.HOURS);
        bookings.save(demoBooking(customer.getId(), shop.getId(), dog.getId(), "grooming", today));
        bookings.save(demoBooking(customer.getId(), shop.getId(), cat.getId(), "boarding", today));
    }

    private static Booking demoBooking(String userId, String shopId, String petId, String type, Instant when) {
        BookingItem item = new BookingItem();
        item.petId = petId;
        item.bookingType = type;
        if ("boarding".equals(type)) {
            LocalDate day = LocalDate.ofInstant(when, ZoneId.of("Asia/Bangkok"));
            item.roomTypeId = "room-std";
            item.checkIn = day.toString();
            item.checkOut = day.plusDays(1).toString();
            item.unitPrice = BigDecimal.valueOf(400);
        } else {
            item.serviceId = "svc-bath";
            item.startAt = when;
            item.endAt = when.plus(1, ChronoUnit.HOURS);
            item.unitPrice = BigDecimal.valueOf(300);
        }
        Booking b = new Booking();
        b.userId = userId;
        b.shopId = shopId;
        b.totalPrice = item.unitPrice;
        b.createdAt = Instant.now();
        b.updatedAt = b.createdAt;
        b.items.add(item);
        return b;
    }
}
