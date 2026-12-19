package com.example.project.promotion.model;

/** สถานะการอนุมัติโปรโมชั่น: PENDING = รอตรวจ, APPROVED = อนุมัติแล้ว (ลูกค้าใช้ได้ถ้าเปิดใช้งาน), REJECTED = ไม่อนุมัติ (ร้านแก้แล้วส่งตรวจใหม่ได้) */
public enum ApprovalStatus { PENDING, APPROVED, REJECTED }
