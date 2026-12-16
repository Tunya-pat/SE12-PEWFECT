package com.example.project.admin.policy.model;

/** ACTIVE = ใช้อยู่ตอนนี้, SCHEDULED = รอถึงวันมีผล, ENDED = ถูกนโยบายใหม่แทนที่แล้ว, CANCELLED = ยกเลิกก่อนมีผล */
public enum PolicyState { ACTIVE, SCHEDULED, ENDED, CANCELLED }
