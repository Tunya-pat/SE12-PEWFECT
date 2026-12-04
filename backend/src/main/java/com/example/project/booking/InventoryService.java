package com.example.project.booking;

import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** จัดการ "ที่ว่าง" ทั้งคิวอาบน้ำ/ตัดขน (TimeSlot) และห้องฝากเลี้ยงรายคืน (RoomNight) */
@Service
public class InventoryService {

    private final MongoTemplate mongo;

    public InventoryService(MongoTemplate mongo) { this.mongo = mongo; }

    public void releaseSlot(String slotId) {
        mongo.updateFirst(new Query(Criteria.where("id").is(slotId)),
                new Update().inc("available", 1), TimeSlot.class);
    }

    private boolean reserveNight(String roomTypeId, LocalDate d) {
        Query q = new Query(Criteria.where("roomTypeId").is(roomTypeId)
                .and("date").is(d.toString()).and("available").gt(0));
        return mongo.updateFirst(q, new Update().inc("available", -1), RoomNight.class).getModifiedCount() == 1;
    }

    private void releaseNight(String roomTypeId, LocalDate d) {
        mongo.updateFirst(new Query(Criteria.where("roomTypeId").is(roomTypeId).and("date").is(d.toString())),
                new Update().inc("available", 1), RoomNight.class);
    }

    /** กันห้องทุกคืนตั้งแต่ checkIn ถึงก่อน checkOut ถ้าคืนไหนเต็มให้คืนคืนที่กันไปแล้วและตอบ false */
    public boolean reserveNights(String roomTypeId, LocalDate checkIn, LocalDate checkOut) {
        List<LocalDate> done = new ArrayList<>();
        for (LocalDate d = checkIn; d.isBefore(checkOut); d = d.plusDays(1)) {
            if (!reserveNight(roomTypeId, d)) {
                done.forEach(x -> releaseNight(roomTypeId, x));
                return false;
            }
            done.add(d);
        }
        return true;
    }

    public void releaseNights(String roomTypeId, LocalDate checkIn, LocalDate checkOut) {
        for (LocalDate d = checkIn; d.isBefore(checkOut); d = d.plusDays(1)) releaseNight(roomTypeId, d);
    }

    /** เรียกตอนใบจองถูกยกเลิกหรือปฏิเสธ: คืนทั้งคิวและห้องของทุกรายการในใบจอง */
    public void releaseBooking(Booking b) {
        for (BookingItem it : b.items) {
            if (it.timeSlotId != null) releaseSlot(it.timeSlotId);
            if (it.roomTypeId != null && it.checkIn != null && it.checkOut != null) {
                releaseNights(it.roomTypeId, LocalDate.parse(it.checkIn), LocalDate.parse(it.checkOut));
            }
        }
    }
}