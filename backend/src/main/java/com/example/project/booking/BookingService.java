package com.example.project.booking;

import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;

@Service
public class BookingService {

    private final BookingRepository bookingRepo;
    private final TimeSlotRepository slotRepo;
    private final NotificationRepository notifRepo;
    private final MongoTemplate mongo;
    private final InventoryService inventory;   // [แก้ 1] ตัวคืนคิว/ห้อง

    public BookingService(BookingRepository bookingRepo, TimeSlotRepository slotRepo,
                          NotificationRepository notifRepo, MongoTemplate mongo,
                          InventoryService inventory) {   // [แก้ 1] เพิ่ม parameter
        this.bookingRepo = bookingRepo;
        this.slotRepo = slotRepo;
        this.notifRepo = notifRepo;
        this.mongo = mongo;
        this.inventory = inventory;   // [แก้ 1]
    }

    public List<TimeSlot> getAvailableSlots(String shopId, String serviceId) {
        Instant now = Instant.now();
        return slotRepo.findByShopIdAndServiceIdAndOpenTrueAndAvailableGreaterThanOrderByStartAt(
                shopId, serviceId, 0).stream().filter(slot -> slot.startAt.isAfter(now)).toList();
    }

    public List<Booking> getBookingsByUser(String userId) {
        return bookingRepo.findByUserIdOrderByCreatedAtDesc(userId);
    }

    public Booking getBookingById(String id) {
        return bookingRepo.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Booking not found: " + id));
    }

    public List<Notification> getNotifications(String userId) {
        return notifRepo.findByUserIdOrderByCreatedAtDesc(userId);
    }

    public Booking createBooking(Booking req) {
        if (req.items == null || req.items.isEmpty()) {
            throw new IllegalArgumentException("Booking must have at least 1 item");
        }

        BigDecimal total = BigDecimal.ZERO;
        for (BookingItem item : req.items) {
            // [แก้ 2] ฝากเลี้ยงต้องจองผ่าน /api/boarding-bookings เท่านั้น ไม่งั้นจะไม่ได้กันห้อง
            if ("boarding".equalsIgnoreCase(item.bookingType)) {
                throw new IllegalArgumentException("Boarding must use /api/boarding-bookings");
            }
            if ("grooming".equalsIgnoreCase(item.bookingType) && item.timeSlotId != null && !item.timeSlotId.isBlank()) {
                Query q = new Query(Criteria.where("_id").is(item.timeSlotId)
                        .and("open").is(true)
                        .and("available").gt(0));
                Update u = new Update().inc("available", -1);
                TimeSlot updatedSlot = mongo.findAndModify(
                        q, u, FindAndModifyOptions.options().returnNew(true), TimeSlot.class);
                if (updatedSlot == null) {
                    throw new IllegalStateException("Time slot is full or unavailable: " + item.timeSlotId);
                }
            }
            BigDecimal price = item.unitPrice != null ? item.unitPrice : BigDecimal.ZERO;
            total = total.add(price);
        }

        Instant now = Instant.now();
        req.id = null;
        req.status = BookingStatus.PENDING;
        req.totalPrice = total;
        req.createdAt = now;
        req.updatedAt = now;
        req.history.clear();
        req.history.add(new StatusChange(null, BookingStatus.PENDING,
                req.userId != null ? req.userId : "system", "Created booking"));

        Booking saved = bookingRepo.save(req);
        if (saved.userId != null && !saved.userId.isBlank()) {
            notifRepo.save(new Notification(saved.userId, saved.id,
                    "สร้างคำขอจองเรียบร้อยแล้ว สถานะ: " + saved.status));
        }
        return saved;
    }

    public Booking changeStatus(String id, Map<String, Object> body) {
        Booking b = getBookingById(id);
        String statusStr = body.get("status") != null ? body.get("status").toString() : null;
        if (statusStr == null || statusStr.isBlank()) {
            throw new IllegalArgumentException("Missing status");
        }
        BookingStatus nextStatus = BookingStatus.valueOf(statusStr.trim().toUpperCase());
        BookingStatus prevStatus = b.status;

        // [แก้ 3] สถานะที่จบแล้วเปลี่ยนต่อไม่ได้ (กันยกเลิกซ้ำแล้วคืนคิวซ้ำ)
        if (prevStatus == BookingStatus.CANCELLED || prevStatus == BookingStatus.REJECTED
                || prevStatus == BookingStatus.COMPLETED) {
            throw new IllegalStateException("Booking is already " + prevStatus);
        }

        String changedBy = body.get("changedBy") != null ? body.get("changedBy").toString() : "staff";
        String reason = body.get("reason") != null ? body.get("reason").toString() : "";

        Instant now = Instant.now();
        b.status = nextStatus;
        b.updatedAt = now;

        if (nextStatus == BookingStatus.REJECTED) {
            b.rejectReason = reason;
        } else if (nextStatus == BookingStatus.CANCELLED) {
            b.cancelReason = reason;
            b.cancelledAt = now;
        }

        b.history.add(new StatusChange(prevStatus, nextStatus, changedBy, reason));
        Booking saved = bookingRepo.save(b);

        // [แก้ 3] ยกเลิกหรือปฏิเสธแล้วคืนคิว/ห้องให้กลับมาว่าง
        if (nextStatus == BookingStatus.CANCELLED || nextStatus == BookingStatus.REJECTED) {
            inventory.releaseBooking(saved);
        }

        if (saved.userId != null && !saved.userId.isBlank()) {
            notifRepo.save(new Notification(saved.userId, saved.id,
                    "สถานะการจองเปลี่ยนจาก " + prevStatus + " เป็น " + nextStatus));
        }
        return saved;
    }
}
