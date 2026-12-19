package com.example.project.mock;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;
import com.example.project.external.booking.BookingGateway;
import com.example.project.external.booking.BookingInfo;

/** ⚠️ MOCK — แทนระบบ Booking (S4) ชั่วคราว (ข้อมูลตรงกับ mock ใน frontend) */
@Component
public class MockBookingGateway implements BookingGateway {
    private static BookingInfo b(String id, String customerId, String shopId, String customer, String phone, String pet, String breed,
                                 String service, String at, String status, int price) {
        return new BookingInfo("PWF-2569-" + id, customerId, shopId, customer, phone, pet, breed, service,
            LocalDateTime.parse(at), status, BigDecimal.valueOf(price));
    }

    private static final List<BookingInfo> ALL = List.of(
        b("0842", "CUS-001", "SHP-01", "คุณพิมพ์ชนก วงศ์สุวรรณ", "092-447-8810", "น้องไข่ต้ม", "ปอมเมอเรเนียน", "อาบน้ำ + ตัดแต่งทรง Spa", "2026-12-12T13:30", "PENDING_PAYMENT", 890),
        b("0838", "CUS-001", "SHP-02", "คุณพิมพ์ชนก วงศ์สุวรรณ", "092-447-8810", "น้องโมจิ", "สก๊อตติชโฟลด์", "อาบน้ำออร์แกนิก", "2026-12-13T11:00", "PENDING_PAYMENT", 590),
        b("0835", "CUS-001", "SHP-01", "คุณพิมพ์ชนก วงศ์สุวรรณ", "092-447-8810", "น้องโมจิ", "สก๊อตติชโฟลด์", "ฝากเลี้ยง Cozy Suite (2 คืน)", "2026-12-15T10:00", "PENDING_PAYMENT", 1300),
        b("0850", "CUS-001", "SHP-01", "คุณพิมพ์ชนก วงศ์สุวรรณ", "092-447-8810", "น้องไข่ต้ม", "ปอมเมอเรเนียน", "ตัดเล็บ + เช็ดหู", "2026-12-20T09:00", "CANCELLED", 250),
        b("0843", "CUS-002", "SHP-02", "คุณมานพ ทองดี", "081-234-5678", "น้องถั่วต้ม", "ชิวาวา", "อาบน้ำออร์แกนิก", "2026-12-14T15:00", "PENDING_PAYMENT", 590),
        // การจองของ SHP-01 ที่ลูกค้าไม่ได้ใช้ระบบ login ตัวอย่าง (ไว้ให้หน้าร้านค้ามีข้อมูลหลายแบบ)
        b("0819", "CUS-101", "SHP-01", "คุณนภา ศรีทอง", "083-901-2275", "น้องโกโก้", "โกลเดน รีทรีฟเวอร์", "ฝากเลี้ยง Cozy Suite (3 คืน)", "2026-12-10T10:00", "PENDING_PAYMENT", 1950),
        b("0925", "CUS-102", "SHP-01", "คุณอรุณี ใจดี", "087-320-4419", "น้องซาลาเปา", "ปั๊ก", "อาบน้ำ + ตัดขน", "2026-12-11T11:00", "PENDING_PAYMENT", 750),
        b("0928", "CUS-103", "SHP-01", "คุณภูมิ สายชล", "090-118-7762", "น้องบิสกิต", "คอร์กี้", "ฝากเลี้ยง 1 คืน", "2026-12-14T09:00", "PENDING_PAYMENT", 650),
        b("0851", "CUS-001", "SHP-01", "คุณพิมพ์ชนก วงศ์สุวรรณ", "092-447-8810","น้องไข่ต้ม", "ปอมเมอเรเนียน", "อาบน้ำ + ตัดขน", "2026-12-22T10:00", "PENDING_PAYMENT", 650)
    );
    private static final Map<String, BookingInfo> BY_ID = ALL.stream().collect(Collectors.toMap(BookingInfo::bookingId, Function.identity()));

    @Override
    public Optional<BookingInfo> findById(String bookingId) {
        return Optional.ofNullable(BY_ID.get(bookingId));
    }

    @Override
    public List<BookingInfo> findByShopId(String shopId) {
        return ALL.stream().filter(b -> b.shopId().equals(shopId)).toList();
    }

    @Override
    public List<BookingInfo> findByCustomerId(String customerId) {
        return ALL.stream().filter(b -> b.customerId().equals(customerId)).toList();
    }
}
