package com.example.project.domain.payment;

/** PENDING = ส่งสลิปแล้วรอตรวจ, PENDING_REVIEW = ตรวจอัตโนมัติไม่ได้ รอ admin, CONFIRMED = ยืนยันแล้ว, REJECTED = ไม่ผ่าน (ส่งสลิปใหม่ได้) */
public enum PaymentStatus { PENDING, PENDING_REVIEW, CONFIRMED, REJECTED }
