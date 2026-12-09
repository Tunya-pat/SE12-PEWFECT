package com.example.project.dashboard;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/dashboard")
public class DashboardController {
    private final DashboardService service;

    public DashboardController(DashboardService service) { this.service = service; }

    @GetMapping("/summary")
    public DashboardSummary summary(@RequestParam(defaultValue = "30") int days,
                                    @RequestParam(required = false) String shopId) {
        return service.summary(Math.max(1, Math.min(days, 365)), shopId);
    }

    /** รายการขายของวันเดียว เช่น /api/dashboard/day?date=2026-12-07 (กดแท่งกราฟแล้วดูรายละเอียด) */
    @GetMapping("/day")
    public List<DaySale> day(@RequestParam String date, @RequestParam(required = false) String shopId) {
        try {
            return service.day(LocalDate.parse(date), shopId);
        } catch (DateTimeParseException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "รูปแบบวันที่ไม่ถูกต้อง ใช้ yyyy-MM-dd");
        }
    }
}
