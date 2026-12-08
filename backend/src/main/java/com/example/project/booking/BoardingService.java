package com.example.project.booking;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;

@Service
public class BoardingService {

    private static final ZoneId BKK = ZoneId.of("Asia/Bangkok");

    private final BookingRepository bookings;
    private final NotificationRepository notifications;
    private final InventoryService inventory;

    public BoardingService(BookingRepository bookings, NotificationRepository notifications, InventoryService inventory) {
        this.bookings = bookings;
        this.notifications = notifications;
        this.inventory = inventory;
    }

    private static LocalDate parse(String s) {
        try { return LocalDate.parse(s); }
        catch (RuntimeException e) { // รวม DateTimeParseException และ null
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "รูปแบบวันที่ต้องเป็น yyyy-MM-dd");
        }
    }

    /** จองฝากเลี้ยง: ใช้ห้อง 1 ห้องทุกคืนตั้งแต่วันเข้าถึงก่อนวันออก */
    public Booking create(String userId, String shopId, String note, String petId, String roomTypeId,
                          String checkInStr, String checkOutStr, BigDecimal pricePerNight) {
        if (petId == null || petId.isBlank() || roomTypeId == null || roomTypeId.isBlank() || pricePerNight == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "ข้อมูลไม่ครบ");
        }
        LocalDate in = parse(checkInStr);
        LocalDate out = parse(checkOutStr);
        if (!out.isAfter(in)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "วันออกต้องหลังวันเข้า");
        }
        if (in.isBefore(LocalDate.now(BKK))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "วันเข้าต้องไม่เป็นอดีต");
        }
        long nights = ChronoUnit.DAYS.between(in, out);

        if (!inventory.reserveNights(roomTypeId, in, out)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "ห้องไม่ว่างครบทุกคืนในช่วงนี้");
        }
        try {
            BookingItem it = new BookingItem();
            it.petId = petId;
            it.bookingType = "boarding";
            it.roomTypeId = roomTypeId;
            it.checkIn = in.toString();
            it.checkOut = out.toString();
            it.startAt = in.atStartOfDay(BKK).toInstant();
            it.endAt = out.atStartOfDay(BKK).toInstant();
            it.unitPrice = pricePerNight.multiply(BigDecimal.valueOf(nights)); // ราคารวมของรายการ = ราคาต่อคืน x จำนวนคืน

            Booking b = new Booking();
            b.userId = userId;
            b.shopId = shopId;
            b.note = note;
            b.status = BookingStatus.PENDING;
            b.items = new ArrayList<>();
            b.items.add(it);
            b.totalPrice = it.unitPrice;
            b.createdAt = Instant.now();
            b.updatedAt = b.createdAt;
            b.history.add(new StatusChange(null, BookingStatus.PENDING, userId, "สร้างการจองฝากเลี้ยง"));
            b = bookings.save(b);
            notifications.save(new Notification(userId, b.id, "ส่งคำขอจองฝากเลี้ยงแล้ว รอร้านยืนยัน"));
            return b;
        } catch (RuntimeException e) {
            inventory.releaseNights(roomTypeId, in, out);   // บันทึกไม่สำเร็จ ต้องคืนห้อง
            throw e;
        }
    }
}