package com.example.project.servicestatus;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Function;
import com.example.project.booking.Booking;
import com.example.project.booking.BookingItem;
import com.example.project.placeholder.ServiceType; // PLACEHOLDER: ใช้ ServiceType ของทีมระบบจองเมื่อรวมโค้ด

/**
 * ลำดับขั้นตอนบริการ (U1) พนักงานเปลี่ยนสถานะได้ทีละขั้น ห้ามข้ามขั้น
 * ขั้นกลางขึ้นกับบริการที่ลูกค้าจองจริง (ทุกรายการในใบจอง):
 *   จองอาบน้ำอย่างเดียว:  รอดำเนินการ → กำลังอาบน้ำ → เสร็จสิ้น/พร้อมรับกลับ
 *   จองตัดขนอย่างเดียว:   รอดำเนินการ → กำลังตัดขน → เสร็จสิ้น/พร้อมรับกลับ
 *   จองอาบน้ำ + ตัดขน:    รอดำเนินการ → กำลังอาบน้ำ → กำลังตัดขน → เสร็จสิ้น/พร้อมรับกลับ
 *   ฝากเลี้ยง:            รอดำเนินการ → กำลังฝากเลี้ยง → เสร็จสิ้น/พร้อมรับกลับ
 *   ฝากเลี้ยง + อาบน้ำ:   รอดำเนินการ → กำลังฝากเลี้ยง → กำลังอาบน้ำ → เสร็จสิ้น/พร้อมรับกลับ (อาบก่อนรับกลับ)
 */
public final class StatusFlow {
    /** ลำดับมาตรฐานของทุกขั้น ใช้เรียงขั้นและหา "ขั้นถัดไป" */
    static final List<ServiceStatus> ORDER = List.of(ServiceStatus.WAITING, ServiceStatus.BOARDING,
            ServiceStatus.BATHING, ServiceStatus.GROOMING, ServiceStatus.COMPLETED);

    private StatusFlow() {}

    /** ขั้นตอนแบบเดิมตามประเภทบริการ (ใช้เมื่อไม่รู้ว่าจองบริการย่อยอะไร: อาบน้ำตัดขน = อาบน้ำ + ตัดขน) */
    public static List<ServiceStatus> stepsFor(ServiceType type) {
        if (type == ServiceType.BOARDING) {
            return List.of(ServiceStatus.WAITING, ServiceStatus.BOARDING, ServiceStatus.COMPLETED);
        }
        return List.of(ServiceStatus.WAITING, ServiceStatus.BATHING, ServiceStatus.GROOMING, ServiceStatus.COMPLETED);
    }

    /**
     * ขั้นตอนตามบริการที่จองในใบจองนี้
     * @param serviceName หาชื่อบริการจาก serviceId (เช่น "อาบน้ำ", "ตัดขน") คืน null ถ้าไม่รู้จัก
     */
    public static List<ServiceStatus> stepsFor(Booking booking, Function<String, String> serviceName) {
        if (booking == null || booking.items == null || booking.items.isEmpty()) {
            return stepsFor(booking == null ? null : booking.getServiceType());
        }
        Set<ServiceStatus> middle = EnumSet.noneOf(ServiceStatus.class);
        for (BookingItem item : booking.items) {
            if ("boarding".equals(item.bookingType)) {
                middle.add(ServiceStatus.BOARDING);
            } else {
                middle.addAll(groomingSteps(item.serviceId, serviceName));
            }
        }
        List<ServiceStatus> steps = new ArrayList<>();
        for (ServiceStatus s : ORDER) {
            if (s == ServiceStatus.WAITING || s == ServiceStatus.COMPLETED || middle.contains(s)) steps.add(s);
        }
        return List.copyOf(steps);
    }

    /** ดูจากชื่อบริการ (และรหัสบริการ) ว่ามีอาบน้ำ/ตัดขน ถ้าดูไม่ออกถือว่าเป็นอาบน้ำ + ตัดขนแบบเดิม */
    static Set<ServiceStatus> groomingSteps(String serviceId, Function<String, String> serviceName) {
        String name = serviceId == null || serviceName == null ? null : serviceName.apply(serviceId);
        String text = ((name == null ? "" : name) + " " + (serviceId == null ? "" : serviceId)).toLowerCase(Locale.ROOT);
        Set<ServiceStatus> found = EnumSet.noneOf(ServiceStatus.class);
        if (text.contains("อาบ") || text.contains("สปา") || text.contains("bath") || text.contains("spa")) {
            found.add(ServiceStatus.BATHING);
        }
        if (text.contains("ตัด") || text.contains("groom") || text.contains("cut") || text.contains("trim")) {
            found.add(ServiceStatus.GROOMING);
        }
        if (found.isEmpty()) {
            found.add(ServiceStatus.BATHING);
            found.add(ServiceStatus.GROOMING);
        }
        return found;
    }

    /** ขั้นถัดไปของสถานะปัจจุบัน (null = ยังไม่เช็คอิน) หรือ null ถ้าจบแล้ว */
    public static ServiceStatus next(ServiceType type, ServiceStatus current) {
        return next(stepsFor(type), current);
    }

    /**
     * ขั้นถัดไปในรายการขั้นตอนนี้ ถ้าสถานะปัจจุบันไม่อยู่ในรายการ (เช่น ข้อมูลเก่าก่อนแยกขั้นตามบริการ)
     * ให้ไปขั้นแรกที่อยู่หลังสถานะปัจจุบันตามลำดับมาตรฐาน
     */
    public static ServiceStatus next(List<ServiceStatus> steps, ServiceStatus current) {
        if (current == null) return steps.get(0);
        if (current == ServiceStatus.COMPLETED) return null;
        int i = steps.indexOf(current);
        if (i >= 0) return i + 1 < steps.size() ? steps.get(i + 1) : null;
        int rank = ORDER.indexOf(current);
        return steps.stream().filter(s -> ORDER.indexOf(s) > rank).findFirst().orElse(null);
    }

    /** ชื่อบริการที่แสดงบนหน้าเว็บ เช่น "อาบน้ำ + ตัดขน" หรือ "ฝากเลี้ยง + อาบน้ำ" */
    public static String serviceLabel(List<ServiceStatus> steps) {
        List<String> parts = new ArrayList<>();
        if (steps.contains(ServiceStatus.BOARDING)) parts.add("ฝากเลี้ยง");
        if (steps.contains(ServiceStatus.BATHING)) parts.add("อาบน้ำ");
        if (steps.contains(ServiceStatus.GROOMING)) parts.add("ตัดขน");
        return parts.isEmpty() ? "-" : String.join(" + ", parts);
    }
}
