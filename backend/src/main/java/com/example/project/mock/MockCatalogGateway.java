package com.example.project.mock;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Component;
import com.example.project.external.booking.BookingGateway;
import com.example.project.external.booking.BookingInfo;
import com.example.project.external.catalog.CatalogBooking;
import com.example.project.external.catalog.CatalogGateway;
import com.example.project.external.catalog.CatalogService;
import com.example.project.external.catalog.CatalogShop;

/**
 * ⚠️ MOCK — แทนข้อมูลร้าน/บริการ (S9) และการจอง (S4) สำหรับระบบโปรโมชั่น
 * ร้านใช้รหัสเดียวกับ MockShopGateway และการจองอ่านจาก BookingGateway (MockBookingGateway)
 * ระบบหลักยังไม่มีรายการบริการของร้าน จึงกำหนดไว้ที่นี่ และจับคู่การจองกับบริการตามรหัสการจอง
 */
@Component
public class MockCatalogGateway implements CatalogGateway {
    private static final Map<String, CatalogShop> SHOPS = new LinkedHashMap<>();
    static {
        shop("SHP-01", "Pawfect สุขุมวิท 39",
                svc("S01-GROOM", "อาบน้ำ + ตัดแต่งขน"), svc("S01-NAIL", "ตัดเล็บ + เช็ดหู"), svc("S01-BOARD", "ฝากเลี้ยง"));
        shop("SHP-02", "Paws & Claws อารีย์", svc("S02-BATH", "อาบน้ำออร์แกนิก"), svc("S02-BOARD", "ฝากเลี้ยง"));
        shop("SHP-03", "Meow Villa ทองหล่อ", svc("S03-GROOM", "อาบน้ำแมว"), svc("S03-BOARD", "ฝากเลี้ยงแมว"));
        shop("SHP-04", "Happy Tail เชียงใหม่", svc("S04-GROOM", "อาบน้ำ + ตัดขน"), svc("S04-BOARD", "ฝากเลี้ยง"));
    }

    /** การจองใน MockBookingGateway → บริการที่จอง */
    private static final Map<String, List<String>> BOOKING_SERVICES = Map.of(
            "PWF-2569-0842", List.of("S01-GROOM"),
            "PWF-2569-0838", List.of("S02-BATH"),
            "PWF-2569-0835", List.of("S01-BOARD"),
            "PWF-2569-0850", List.of("S01-NAIL"),
            "PWF-2569-0843", List.of("S02-BATH"),
            "PWF-2569-0819", List.of("S01-BOARD"),
            "PWF-2569-0925", List.of("S01-GROOM"),
            "PWF-2569-0928", List.of("S01-BOARD"));

    private final BookingGateway bookings;

    public MockCatalogGateway(BookingGateway bookings) {
        this.bookings = bookings;
    }

    private static CatalogService svc(String id, String name) { return new CatalogService(id, name); }

    private static void shop(String id, String name, CatalogService... services) {
        SHOPS.put(id, new CatalogShop(id, name, List.of(services)));
    }

    @Override
    public Optional<CatalogShop> findShop(String shopId) {
        return Optional.ofNullable(shopId == null ? null : SHOPS.get(shopId));
    }

    @Override
    public Map<String, String> allServiceNames() {
        Map<String, String> names = new LinkedHashMap<>();
        SHOPS.values().forEach(s -> s.services().forEach(i -> names.put(i.serviceId(), i.serviceName())));
        return names;
    }

    @Override
    public Optional<CatalogBooking> findBooking(String bookingId) {
        return bookings.findById(bookingId).map(this::toCatalog);
    }

    @Override
    public String customerName(String customerId) {
        return bookings.findByCustomerId(customerId).stream().findFirst()
                .map(BookingInfo::customerName).orElse(customerId);
    }

    private CatalogBooking toCatalog(BookingInfo b) {
        List<String> services = BOOKING_SERVICES.getOrDefault(b.bookingId(), guessServices(b));
        return new CatalogBooking(b.bookingId(), b.customerId(), b.shopId(), b.petName(), services,
                b.totalPrice(), b.appointmentAt(), b.status());
    }

    /** การจองที่ไม่ได้กำหนดไว้: เดาจากชื่อบริการ (ฝากเลี้ยง / อื่น ๆ) ด้วยบริการแรกของร้านที่ตรงประเภท */
    private static List<String> guessServices(BookingInfo b) {
        CatalogShop shop = SHOPS.get(b.shopId());
        if (shop == null) return List.of();
        boolean boarding = b.serviceName() != null && b.serviceName().contains("ฝากเลี้ยง");
        return shop.services().stream()
                .filter(s -> s.serviceId().endsWith("-BOARD") == boarding)
                .map(CatalogService::serviceId).limit(1).toList();
    }
}
