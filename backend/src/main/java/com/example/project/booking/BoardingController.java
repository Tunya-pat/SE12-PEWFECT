package com.example.project.booking;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** ชั่วคราว: userId รับจากผู้เรียก รอ S1 (JWT) / pricePerNight รอดึงจาก S9 RoomType */
@RestController
@RequestMapping("/api")
public class BoardingController {

    public record BoardingRequest(String userId, String shopId, String note, String petId, String roomTypeId,
                                  String checkIn, String checkOut, BigDecimal pricePerNight) {}
    // fromDate รวม, toDate ไม่รวม เช่น 2026-12-20 ถึง 2026-12-27 = เปิด 7 คืน
    public record NightsRequest(String shopId, String roomTypeId, String fromDate, String toDate, int capacity) {}

    private final BoardingService boarding;
    private final RoomNightRepository nights;

    public BoardingController(BoardingService boarding, RoomNightRepository nights) {
        this.boarding = boarding;
        this.nights = nights;
    }

    /** ดูความจุรายคืน (คืนสุดท้ายคือก่อนวันออก 1 วัน) */
    @GetMapping("/room-availability")
    public List<RoomNight> availability(@RequestParam String roomTypeId,
                                        @RequestParam String checkIn, @RequestParam String checkOut) {
        return nights.findNights(roomTypeId, checkIn, checkOut);
    }

    @PostMapping("/boarding-bookings")
    @ResponseStatus(HttpStatus.CREATED)
    public Booking create(@RequestBody BoardingRequest r) {
        return boarding.create(r.userId(), r.shopId(), r.note(), r.petId(), r.roomTypeId(),
                r.checkIn(), r.checkOut(), r.pricePerNight());
    }

    /** ร้านเปิดห้องรายคืน (ชั่วคราวไว้ทดสอบ ภายหลังย้ายไปให้ร้านจัดการ) คืนที่มีอยู่แล้วจะข้าม */
    @PostMapping("/room-nights")
    @ResponseStatus(HttpStatus.CREATED)
    public int openNights(@RequestBody NightsRequest r) {
        int created = 0;
        for (LocalDate d = LocalDate.parse(r.fromDate()); d.isBefore(LocalDate.parse(r.toDate())); d = d.plusDays(1)) {
            if (nights.existsByRoomTypeIdAndDate(r.roomTypeId(), d.toString())) continue;
            RoomNight n = new RoomNight();
            n.shopId = r.shopId(); n.roomTypeId = r.roomTypeId(); n.date = d.toString();
            n.capacity = r.capacity(); n.available = r.capacity();
            nights.save(n);
            created++;
        }
        return created;
    }
}