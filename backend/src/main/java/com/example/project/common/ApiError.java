package com.example.project.common;

import java.time.Instant;
import java.util.Map;

/** รูปแบบ error เดียวกันทุก API — frontend อ่าน message ไปแสดง และ fieldErrors ไปผูกกับช่องในฟอร์ม */
public record ApiError(int status, String code, String message, Map<String, String> fieldErrors, Instant timestamp) {
    public static ApiError of(int status, String code, String message, Map<String, String> fieldErrors) {
        return new ApiError(status, code, message, fieldErrors == null ? Map.of() : fieldErrors, Instant.now());
    }
}
