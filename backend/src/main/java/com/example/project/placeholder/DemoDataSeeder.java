package com.example.project.placeholder;

import com.example.project.booking.Booking;
import com.example.project.booking.BookingItem;
import com.example.project.booking.BookingRepository;
import com.example.project.booking.BookingStatus;
import com.example.project.booking.RoomNight;
import com.example.project.booking.TimeSlot;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Component;

/**
 * PLACEHOLDER — ใส่ข้อมูลตัวอย่าง (ลูกค้า พนักงาน สัตว์เลี้ยง ร้าน การจอง) ตอนเปิด Backend
 * เฉพาะเมื่อ collection users ยังว่าง (การจองใช้คลาส Booking จริงของทีมระบบจอง) เพื่อให้ทดลองระบบไดอารี่ได้ก่อนรวมกับทีมอื่น
 * ลบไฟล์นี้เมื่อมีระบบสมาชิก/ร้าน/การจองจริงแล้ว
 */
@Component
@ConditionalOnProperty(name = "app.seed.enabled", havingValue = "true", matchIfMissing = true)
public class DemoDataSeeder implements CommandLineRunner {
    private static final String CUSTOMER = "demo-user";
    private static final String SHOP = "shop1";

    private final DemoUserRepository users;
    private final PetProfileRepository pets;
    private final DemoShopRepository shops;
    private final BookingRepository bookings;
    private final MongoTemplate mongo;
    private final Clock clock;

    public DemoDataSeeder(DemoUserRepository users, PetProfileRepository pets, DemoShopRepository shops,
                          BookingRepository bookings, MongoTemplate mongo, Clock clock) {
        this.users = users;
        this.pets = pets;
        this.shops = shops;
        this.bookings = bookings;
        this.mongo = mongo;
        this.clock = clock;
    }

    @Override
    public void run(String... args) {
        shops.findById(SHOP).orElseGet(() -> shops.save(new Shop(SHOP, "ร้านตัวอย่าง Pawfect")));
        users.findById(CUSTOMER).orElseGet(() -> users.save(new User(CUSTOMER, "ลูกค้าตัวอย่าง", UserRole.CUSTOMER, null)));
        users.findById("demo-staff").orElseGet(() -> users.save(new User("demo-staff", "พนักงานตัวอย่าง", UserRole.STAFF, SHOP)));
        pets.findById("pet1").orElseGet(() -> pets.save(new PetProfile("pet1", "ปุยฝ้าย", "สุนัข", CUSTOMER)));
        pets.findById("pet2").orElseGet(() -> pets.save(new PetProfile("pet2", "มาร์ชเมลโล่", "แมว", CUSTOMER)));

        LocalDate today = LocalDate.now(clock);
        for (LocalDate day = today; day.isBefore(today.plusDays(30)); day = day.plusDays(1)) {
            addSlot(day.atTime(10, 0).atZone(clock.getZone()).toInstant(), "svc-bath", 60);
            addSlot(day.atTime(14, 0).atZone(clock.getZone()).toInstant(), "svc-cut", 90);
            addRoomNight(day, "room-std", 3);
            addRoomNight(day, "room-vip", 2);
        }
        if (!bookings.existsById("demo-tracking-grooming")) {
            Booking sample = demoBooking(CUSTOMER, SHOP, "pet1", "grooming", clock.instant());
            sample.id = "demo-tracking-grooming";
            bookings.save(sample);
        }
        if (!bookings.existsById("demo-tracking-boarding")) {
            Booking sample = demoBooking(CUSTOMER, SHOP, "pet2", "boarding", clock.instant());
            sample.id = "demo-tracking-boarding";
            bookings.save(sample);
        }
    }

    private void addSlot(Instant startsAt, String serviceId, int minutes) {
        var query = Query.query(Criteria.where("shopId").is(SHOP).and("serviceId").is(serviceId).and("startAt").is(startsAt));
        var values = new Update().setOnInsert("endAt", startsAt.plus(minutes, ChronoUnit.MINUTES))
                .setOnInsert("open", true).setOnInsert("capacity", 2).setOnInsert("available", 2);
        mongo.upsert(query, values, TimeSlot.class);
    }

    private void addRoomNight(LocalDate day, String roomTypeId, int capacity) {
        var query = Query.query(Criteria.where("shopId").is(SHOP).and("roomTypeId").is(roomTypeId).and("date").is(day.toString()));
        var values = new Update().setOnInsert("capacity", capacity).setOnInsert("available", capacity);
        mongo.upsert(query, values, RoomNight.class);
    }

    private static Booking demoBooking(String userId, String shopId, String petId, String type, Instant when) {
        BookingItem item = new BookingItem();
        item.petId = petId;
        item.bookingType = type;
        if ("boarding".equals(type)) {
            LocalDate day = LocalDate.ofInstant(when, ZoneId.of("Asia/Bangkok"));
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
        b.status = BookingStatus.CONFIRMED;
        b.totalPrice = item.unitPrice;
        b.createdAt = Instant.now();
        b.updatedAt = b.createdAt;
        b.items.add(item);
        return b;
    }
}
