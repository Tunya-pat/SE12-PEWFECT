package com.example.project.external.catalog;

import java.util.Map;
import java.util.Optional;

/**
 * ข้อมูลร้าน บริการของร้าน และการจอง ที่ระบบโปรโมชั่นและแต้มสะสม (S6) ต้องใช้ (อ่านอย่างเดียว)
 *
 * <p>ตอนนี้ใช้ MockCatalogGateway เพราะยังไม่ได้สรุปว่ารหัสร้านใช้รูปแบบไหน (collection shops ใช้ตัวเลข,
 * ระบบชำระเงินใช้ SHP-01, ระบบจองใช้ shop1) และระบบหลักยังไม่มีที่เก็บรายการบริการของร้าน
 * เมื่อสรุปแล้วให้ทำ implementation ใหม่ที่อ่านจากระบบร้านค้า (S9) และระบบจอง (S4) แล้วลบ Mock ทิ้ง
 * — โค้ดในแพ็กเกจ promotion ไม่ต้องแก้</p>
 */
public interface CatalogGateway {
    Optional<CatalogShop> findShop(String shopId);

    /** serviceId → ชื่อบริการ ของทุกร้าน (ใช้แสดงชื่อบริการในหน้าแอดมิน) */
    Map<String, String> allServiceNames();

    Optional<CatalogBooking> findBooking(String bookingId);

    /** ชื่อลูกค้าสำหรับแสดงในประวัติการใช้โปรโมชั่น (ไม่พบ = คืนรหัสลูกค้า) */
    String customerName(String customerId);
}
