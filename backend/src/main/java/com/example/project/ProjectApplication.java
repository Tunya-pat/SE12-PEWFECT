package com.example.project;

import java.util.TimeZone;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class ProjectApplication {
    public static void main(String[] args) {
        // MongoDB แปลง LocalDate/LocalDateTime ด้วย timezone ของเครื่อง —
        // ล็อกเป็นเวลาไทยไว้ ไม่ให้วันที่เลื่อนเมื่อรันบน server/Docker ที่ตั้งเป็น UTC
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Bangkok"));
        SpringApplication.run(ProjectApplication.class, args);
    }
}
