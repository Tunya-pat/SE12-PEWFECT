package com.example.project.domain.payment.verification;

/**
 * จุดเชื่อมกับบริการตรวจสลิปภายนอก (Slip Verification Service)
 * ตอนนี้ใช้ MockSlipVerificationService — เมื่อเลือกผู้ให้บริการจริงแล้ว ให้ทำ implementation ใหม่
 * (เรียก API ของผู้ให้บริการ, ใส่ timeout, อ่าน API key จาก environment variable ห้ามใส่ในโค้ด)
 * แล้วตั้ง app.slip-verification.provider ให้ตรงกับตัวใหม่
 *
 * หน้าที่: "อ่าน" ข้อมูลจากสลิปเท่านั้น — การตัดสินว่าผ่านหรือไม่อยู่ใน SlipChecker
 * ถ้าบริการล่ม/ตอบช้าเกิน ให้โยน exception (ระบบจะส่งให้ admin ตรวจเอง)
 */
public interface SlipVerificationService {
    SlipReadResult read(SlipReadRequest request);
}
