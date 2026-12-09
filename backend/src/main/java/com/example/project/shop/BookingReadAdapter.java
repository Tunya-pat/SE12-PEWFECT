package com.example.project.shop;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.bson.Document;
import org.bson.types.Decimal128;
import org.bson.types.ObjectId;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * จุดเดียวที่ระบบจัดการร้านค้า/แดชบอร์ด "อ่าน" ข้อมูลของทีมจองคิวและทีมติดตามสถานะ
 *
 * อ่านแบบ Document ดิบจาก collection bookings / service_status_logs โดย **ไม่ import คลาสของทีมอื่น**
 * ถ้าทีมนั้นเปลี่ยนโครงสร้างข้อมูล (ชื่อฟิลด์/ชื่อ collection) แก้ที่ไฟล์นี้ไฟล์เดียว และโค้ดของทีมอื่นไม่ต้องแตะ
 * ไฟล์นี้อ่านอย่างเดียว ไม่เขียนข้อมูลของทีมอื่น
 */
@Component
public class BookingReadAdapter {
    static final String BOOKINGS = "bookings";                  // Booking (ทีมจองคิว)
    static final String STATUS_LOGS = "service_status_logs";    // ServiceStatusLog (ทีมติดตามสถานะ)
    private static final List<String> ACTIVE_STATUSES = List.of("PENDING", "CONFIRMED", "IN_SERVICE");
    private static final List<String> DEAD_STATUSES = List.of("CANCELLED", "REJECTED");

    /** 1 บรรทัดรายได้ในใบจอง: bookingType = GROOMING หรือ BOARDING */
    public record Line(String type, BigDecimal amount) {}

    /** ใบจองที่ให้บริการเสร็จแล้ว (นับเป็นรายได้) */
    public record CompletedBooking(String bookingId, String shopId, Instant completedAt, List<Line> lines) {}

    private final MongoTemplate mongo;

    public BookingReadAdapter(MongoTemplate mongo) { this.mongo = mongo; }

    /** จำนวนใบจองของร้านที่ยังไม่จบ (ใช้กันการลบร้านที่ยังมีลูกค้ารอรับบริการ) */
    public long countActiveByShop(String shopId) {
        return mongo.count(new Query(Criteria.where("shopId").is(shopId).and("status").in(ACTIVE_STATUSES)), BOOKINGS);
    }

    /**
     * ใบจองที่เสร็จสิ้นแล้ว ถือว่าเสร็จเมื่อ
     *  (ก) Booking.status = COMPLETED (เวลา = updatedAt) หรือ
     *  (ข) มี service_status_logs สถานะ COMPLETED (เวลา = เวลาของ log ล่าสุด) ซึ่งพนักงานกดในหน้าติดตามสถานะ
     * ถูกยกเลิก/ปฏิเสธแล้วไม่นับ ส่ง shopId ว่างเพื่อเอาทุกร้าน
     */
    public List<CompletedBooking> findCompleted(String shopId) {
        Map<String, Document> docs = new HashMap<>();
        Map<String, Instant> doneAt = new HashMap<>();

        Criteria a = Criteria.where("status").is("COMPLETED");
        if (StringUtils.hasText(shopId)) a = a.and("shopId").is(shopId);
        for (Document d : mongo.find(new Query(a), Document.class, BOOKINGS)) {
            String id = String.valueOf(d.get("_id"));
            docs.put(id, d);
            doneAt.put(id, toInstant(d.get("updatedAt")));
        }

        Map<String, Instant> logDone = new HashMap<>();
        for (Document log : mongo.find(new Query(Criteria.where("statusName").is("COMPLETED")), Document.class, STATUS_LOGS)) {
            String bookingId = String.valueOf(log.get("bookingId"));
            Instant at = toInstant(log.get("updatedAt"));
            if (at != null) logDone.merge(bookingId, at, (x, y) -> x.isAfter(y) ? x : y);
        }
        List<Object> missing = new ArrayList<>();
        for (String id : logDone.keySet()) if (!docs.containsKey(id)) missing.add(idValue(id));
        if (!missing.isEmpty()) {
            for (Document d : mongo.find(new Query(Criteria.where("_id").in(missing)), Document.class, BOOKINGS)) {
                if (StringUtils.hasText(shopId) && !shopId.equals(d.getString("shopId"))) continue;
                docs.put(String.valueOf(d.get("_id")), d);
            }
        }

        List<CompletedBooking> out = new ArrayList<>();
        for (Map.Entry<String, Document> e : docs.entrySet()) {
            Document d = e.getValue();
            if (DEAD_STATUSES.contains(String.valueOf(d.get("status")))) continue;
            Instant at = logDone.getOrDefault(e.getKey(), doneAt.get(e.getKey()));
            if (at == null) at = toInstant(d.get("createdAt"));
            if (at == null) continue;
            out.add(new CompletedBooking(e.getKey(), d.getString("shopId"), at, lines(d)));
        }
        return out;
    }

    private static List<Line> lines(Document booking) {
        List<Line> lines = new ArrayList<>();
        if (booking.get("items") instanceof List<?> items) {
            for (Object o : items) {
                if (o instanceof Document item) {
                    String type = "boarding".equalsIgnoreCase(String.valueOf(item.get("bookingType"))) ? "BOARDING" : "GROOMING";
                    lines.add(new Line(type, toMoney(item.get("unitPrice"))));
                }
            }
        }
        return lines;
    }

    private static Object idValue(String id) { return ObjectId.isValid(id) ? new ObjectId(id) : id; }

    private static Instant toInstant(Object v) {
        if (v instanceof Date d) return d.toInstant();
        if (v instanceof Instant i) return i;
        return null;
    }

    /** Booking.totalPrice/unitPrice เป็น BigDecimal ซึ่ง Spring Data เก็บเป็น String จึงรับได้ทั้ง String และตัวเลข */
    static BigDecimal toMoney(Object v) {
        try {
            if (v instanceof Decimal128 d) return d.bigDecimalValue();
            if (v instanceof Number n) return new BigDecimal(n.toString());
            if (v instanceof String s && !s.isBlank()) return new BigDecimal(s.trim());
        } catch (NumberFormatException ignored) {
            // ข้ามค่าที่อ่านไม่ได้
        }
        return BigDecimal.ZERO;
    }
}
