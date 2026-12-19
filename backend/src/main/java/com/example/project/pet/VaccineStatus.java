package com.example.project.pet;

public enum VaccineStatus {
    NONE,       // ไม่ได้ระบุวันครบกำหนด
    OK,         // ปกติ
    DUE_SOON,   // ใกล้ครบกำหนด (ภายใน PetService.DUE_SOON_DAYS วัน)
    OVERDUE     // เลยกำหนด
}
