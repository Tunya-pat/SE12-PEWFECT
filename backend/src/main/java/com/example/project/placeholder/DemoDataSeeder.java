package com.example.project.placeholder;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

/**
 * PLACEHOLDER — ใส่ข้อมูลตัวอย่าง (ลูกค้า พนักงาน สัตว์เลี้ยง ร้าน การจอง) ตอนเปิด Backend
 * เฉพาะเมื่อ collection bookings ยังว่าง เพื่อให้ทดลองระบบไดอารี่ได้ก่อนรวมกับทีมอื่น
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
        if (bookings.count() > 0) return;

        Shop shop = shops.save(new Shop("ร้านอาบน้ำน้องหมา Pewfect สาขา มทส."));
        User customer = users.save(new User("คุณมานี (ลูกค้าตัวอย่าง)", UserRole.CUSTOMER, null));
        users.save(new User("พนักงานน้ำฝน (พนักงานตัวอย่าง)", UserRole.STAFF, shop.getId()));

        PetProfile dog = pets.save(new PetProfile("ถั่วเหลือง", "สุนัข", customer.getId()));
        PetProfile cat = pets.save(new PetProfile("ส้มโอ", "แมว", customer.getId()));

        Instant today = Instant.now().truncatedTo(ChronoUnit.HOURS);
        bookings.save(new Booking(customer.getId(), dog.getId(), shop.getId(), ServiceType.GROOMING, today));
        bookings.save(new Booking(customer.getId(), cat.getId(), shop.getId(), ServiceType.BOARDING, today));
    }
}
