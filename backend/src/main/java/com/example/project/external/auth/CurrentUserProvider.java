package com.example.project.external.auth;

/**
 * จุดเชื่อมกับระบบ Login ของเพื่อน
 * ตอนนี้ใช้ MockCurrentUserProvider — เมื่อระบบ Login จริงเสร็จ ให้สร้าง implementation ใหม่
 * (เช่น อ่าน JWT) แล้วลบ/ปิด Mock ทิ้ง โค้ดส่วนอื่นไม่ต้องแก้
 */
public interface CurrentUserProvider {
    /** ผู้ใช้ปัจจุบัน — ถ้ายังไม่ได้ login ให้โยน 401 */
    CurrentUser get();
}
