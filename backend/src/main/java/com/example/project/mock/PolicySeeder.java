package com.example.project.mock;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import com.example.project.admin.policy.model.PayoutFrequency;
import com.example.project.admin.policy.model.PayoutSchedule;
import com.example.project.admin.policy.repository.PayoutScheduleRepository;
import com.example.project.admin.policy.model.PlatformFeePolicy;
import com.example.project.admin.policy.repository.PlatformFeePolicyRepository;

/** ข้อมูลตั้งต้นสำหรับพัฒนา (ตรงกับ mock ใน frontend) — ใส่เฉพาะตอน collection ยังว่าง ปิดได้ด้วย app.seed.enabled=false */
@Component
@ConditionalOnProperty(name = "app.seed.enabled", havingValue = "true", matchIfMissing = true)
public class PolicySeeder implements CommandLineRunner {
    private final PlatformFeePolicyRepository policies;
    private final PayoutScheduleRepository schedules;

    public PolicySeeder(PlatformFeePolicyRepository policies, PayoutScheduleRepository schedules) {
        this.policies = policies;
        this.schedules = schedules;
    }

    @Override
    public void run(String... args) {
        if (policies.count() == 0) {
            policies.save(new PlatformFeePolicy(new BigDecimal("10.00"), LocalDate.of(2026, 7, 1), "อัตราเริ่มต้นของแพลตฟอร์ม", "OWN-001", Instant.parse("2026-06-20T03:00:00Z")));
            policies.save(new PlatformFeePolicy(new BigDecimal("8.50"), LocalDate.of(2026, 11, 1), "ลดค่าธรรมเนียมเพื่อดึงร้านค้าใหม่", "OWN-001", Instant.parse("2026-10-20T02:30:00Z")));
        }
        if (schedules.count() == 0) {
            schedules.save(new PayoutSchedule(PayoutFrequency.MONTHLY, 1, LocalTime.of(14, 0), "รอบเริ่มต้นของแพลตฟอร์ม", LocalDateTime.of(2026, 11, 1, 14, 0), false, "OWN-001", Instant.parse("2026-06-20T03:00:00Z")));
            schedules.save(new PayoutSchedule(PayoutFrequency.WEEKLY, 5, LocalTime.of(14, 0), "เปลี่ยนเป็นรายสัปดาห์ให้ร้านค้าได้รับเงินเร็วขึ้น", LocalDateTime.of(2026, 12, 11, 14, 0), true, "OWN-001", Instant.parse("2026-10-20T02:30:00Z")));
        }
    }
}
