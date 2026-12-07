package com.example.project.booking;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import java.util.Map;
import java.util.NoSuchElementException;

/** แปลงข้อผิดพลาดจาก Service เป็นรหัส HTTP ที่ถูกต้อง (เฉพาะแพ็กเกจ booking) */
@RestControllerAdvice(basePackages = "com.example.project.booking")
public class BookingExceptionHandler {

    private static ResponseEntity<Map<String, String>> reply(HttpStatus s, Exception e) {
        return ResponseEntity.status(s).body(Map.of("error", String.valueOf(e.getMessage())));
    }

    @ExceptionHandler(IllegalStateException.class)      // คิวเต็ม / เปลี่ยนสถานะที่จบแล้ว
    public ResponseEntity<Map<String, String>> conflict(IllegalStateException e) { return reply(HttpStatus.CONFLICT, e); }

    @ExceptionHandler(IllegalArgumentException.class)   // ข้อมูลไม่ถูกต้อง
    public ResponseEntity<Map<String, String>> badRequest(IllegalArgumentException e) { return reply(HttpStatus.BAD_REQUEST, e); }

    @ExceptionHandler(NoSuchElementException.class)     // ไม่พบใบจอง
    public ResponseEntity<Map<String, String>> notFound(NoSuchElementException e) { return reply(HttpStatus.NOT_FOUND, e); }
}