package com.example.project.servicestatus;

import java.util.List;
import com.example.project.placeholder.ServiceType; // PLACEHOLDER: ใช้ ServiceType ของทีมระบบจองเมื่อรวมโค้ด

/**
 * ลำดับขั้นตอนบริการ (U1) พนักงานเปลี่ยนสถานะได้ทีละขั้น ห้ามข้ามขั้น
 * อาบน้ำตัดขน: รอดำเนินการ → กำลังอาบน้ำ → กำลังตัดขน → เสร็จสิ้น/พร้อมรับกลับ
 * ฝากเลี้ยง:   รอดำเนินการ → กำลังฝากเลี้ยง → เสร็จสิ้น/พร้อมรับกลับ (ลำดับนี้เดาเอง เอกสารยังไม่ระบุ)
 */
public final class StatusFlow {
    private StatusFlow() {}

    public static List<ServiceStatus> stepsFor(ServiceType type) {
        if (type == ServiceType.BOARDING) {
            return List.of(ServiceStatus.WAITING, ServiceStatus.BOARDING, ServiceStatus.COMPLETED);
        }
        return List.of(ServiceStatus.WAITING, ServiceStatus.BATHING, ServiceStatus.GROOMING, ServiceStatus.COMPLETED);
    }

    /** ขั้นถัดไปของสถานะปัจจุบัน (null = ยังไม่เช็คอิน) หรือ null ถ้าจบแล้ว */
    public static ServiceStatus next(ServiceType type, ServiceStatus current) {
        List<ServiceStatus> steps = stepsFor(type);
        if (current == null) return steps.get(0);
        int i = steps.indexOf(current);
        return (i >= 0 && i + 1 < steps.size()) ? steps.get(i + 1) : null;
    }
}
