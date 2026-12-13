package com.example.project.review;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;
import com.example.project.booking.Booking;
import com.example.project.diary.DiaryUpdate;
import com.example.project.diary.DiaryUpdateRepository;
import com.example.project.placeholder.DemoShopRepository;
import com.example.project.placeholder.ServiceType;

/**
 * ประวัติไดอารี่ของสัตว์เลี้ยง 1 ตัว (ใช้ในหน้า Pet Profile)
 * อ่านอย่างเดียวจากตาราง bookings และ diary_updates — จัดกลุ่มตามการจอง (1 การจอง = 1 หัวข้อที่กดเปิดดูได้)
 */
@Service
public class PetDiaryService {
    private final MongoTemplate mongo;
    private final DiaryUpdateRepository diaries;
    private final DemoShopRepository shops;

    public PetDiaryService(MongoTemplate mongo, DiaryUpdateRepository diaries, DemoShopRepository shops) {
        this.mongo = mongo;
        this.diaries = diaries;
        this.shops = shops;
    }

    /** ไดอารี่ทุกการจองของน้อง (ใหม่สุดก่อน) — ส่ง shopId เมื่อเป็นพนักงาน เพื่อเห็นเฉพาะไดอารี่ของร้านตัวเอง */
    public List<PetDiaryGroup> diaryOf(String petId, String shopId) {
        Criteria criteria = Criteria.where("items.petId").is(petId);
        if (shopId != null && !shopId.isBlank()) criteria = criteria.and("shopId").is(shopId);
        return mongo.find(new Query(criteria), Booking.class).stream()
                .map(this::toGroup)
                .filter(g -> !g.entries().isEmpty())
                .sorted(Comparator.comparing(PetDiaryGroup::serviceDate, Comparator.nullsLast(Comparator.reverseOrder())))
                .toList();
    }

    private PetDiaryGroup toGroup(Booking booking) {
        List<DiaryUpdate> entries = diaries.findByBookingIdOrderByCreatedAtDesc(booking.getId());
        String shopName = booking.getShopId() == null ? "-"
                : shops.findById(booking.getShopId()).map(s -> s.getName()).orElse("-");
        long photos = entries.stream().filter(e -> e.getMediaUrl() != null).count();
        return new PetDiaryGroup(booking.getId(), booking.getShopId(), shopName,
                booking.getServiceType() == ServiceType.BOARDING ? "ฝากเลี้ยง" : "อาบน้ำ-ตัดขน",
                booking.getBookedFor(), entries.size(), (int) photos, entries);
    }

    /** หัวข้อไดอารี่ 1 การจอง: สรุปไว้แสดงตอนยังไม่กดเปิด + รายการโพสต์ทั้งหมด */
    public record PetDiaryGroup(String bookingId, String shopId, String shopName, String serviceLabel,
                                Instant serviceDate, int entryCount, int mediaCount, List<DiaryUpdate> entries) {}
}
