package com.example.project.servicestatus;

/** ค่า status_name ของ Service_Status_Log พร้อมป้ายภาษาไทยที่แสดงบนหน้าเว็บ */
public enum ServiceStatus {
    WAITING("รอดำเนินการ"),
    BATHING("กำลังอาบน้ำ"),
    GROOMING("กำลังตัดขน"),
    BOARDING("กำลังฝากเลี้ยง"),
    COMPLETED("เสร็จสิ้น/พร้อมรับกลับ");

    private final String label;

    ServiceStatus(String label) { this.label = label; }

    public String getLabel() { return label; }
}
