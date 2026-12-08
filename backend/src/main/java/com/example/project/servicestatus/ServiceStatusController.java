package com.example.project.servicestatus;

import java.util.List;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class ServiceStatusController {
    private final ServiceStatusService service;

    public ServiceStatusController(ServiceStatusService service) { this.service = service; }

    /** รายการจองพร้อมสถานะล่าสุด: ลูกค้าส่ง customerId, พนักงานส่ง shopId */
    @GetMapping("/tracking/bookings")
    public List<BookingSummary> bookings(@RequestParam(required = false) String customerId,
                                         @RequestParam(required = false) String shopId) {
        return service.summaries(customerId, shopId);
    }

    @GetMapping("/tracking/bookings/{bookingId}")
    public BookingSummary booking(@PathVariable String bookingId) {
        return service.summary(bookingId);
    }

    /** ประวัติการเปลี่ยนสถานะทั้งหมดของการจอง (เรียงจากเก่าไปใหม่) */
    @GetMapping("/bookings/{bookingId}/status-logs")
    public List<ServiceStatusLog> history(@PathVariable String bookingId) {
        return service.history(bookingId);
    }

    /** U1: พนักงานเปลี่ยนสถานะเป็นขั้นถัดไป */
    @PostMapping("/bookings/{bookingId}/status-logs")
    public ServiceStatusLog update(@PathVariable String bookingId, @Valid @RequestBody UpdateStatus request) {
        return service.updateStatus(bookingId, request.statusName());
    }

    public record UpdateStatus(@NotNull ServiceStatus statusName) {}
}
