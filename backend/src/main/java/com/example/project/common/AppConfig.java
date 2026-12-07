package com.example.project.common;

import java.time.Clock;
import java.time.ZoneId;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class AppConfig implements WebMvcConfigurer {
    @Value("${app.timezone:Asia/Bangkok}")
    private String timezone;

    @Value("${app.cors.allowed-origins:http://localhost:4200}")
    private String[] allowedOrigins;

    /** นาฬิกากลางของระบบ (เวลาไทย) — ใช้แทน LocalDate.now() ตรงๆ เพื่อให้ test กำหนดเวลาได้ */
    @Bean
    public Clock clock() {
        return Clock.system(ZoneId.of(timezone));
    }

    /** ให้ Angular dev server (localhost:4200) เรียก API ได้ */
    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/api/**")
            .allowedOrigins(allowedOrigins)
            .allowedMethods("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS")
            .allowedHeaders("*");
    }
}
