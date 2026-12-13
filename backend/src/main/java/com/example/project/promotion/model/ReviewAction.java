package com.example.project.promotion.model;

/**
 * เหตุการณ์ในประวัติการตรวจ: SUBMITTED = ร้านส่งตรวจ, RESUBMITTED = ร้านแก้แล้วส่งตรวจใหม่,
 * AUTO_APPROVED = ระบบอนุมัติให้ (ผ่านเกณฑ์อัตโนมัติทุกข้อ), APPROVED / REJECTED = แอดมินอนุมัติ / ไม่อนุมัติ
 */
public enum ReviewAction { SUBMITTED, RESUBMITTED, AUTO_APPROVED, APPROVED, REJECTED }
