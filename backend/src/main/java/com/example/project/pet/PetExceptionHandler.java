package com.example.project.pet;

import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;
import java.util.Map;

/** แปลงข้อผิดพลาดของแพ็กเกจ pet เป็น JSON { "error": "ข้อความ" } (ครอบเฉพาะแพ็กเกจนี้) */
@RestControllerAdvice(basePackages = "com.example.project.pet")
public class PetExceptionHandler {

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String, String>> status(ResponseStatusException e) {
        return ResponseEntity.status(e.getStatusCode()).body(Map.of("error", e.getReason() == null ? "" : e.getReason()));
    }

    // ค่า enum หรือรูปแบบวันที่ที่อ่านไม่ได้ เช่น noteType ผิด หรือวันที่ไม่ใช่ yyyy-MM-dd
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<Map<String, String>> unreadable(HttpMessageNotReadableException e) {
        return ResponseEntity.badRequest().body(Map.of("error", "รูปแบบข้อมูลไม่ถูกต้อง (วันที่ต้องเป็น yyyy-MM-dd)"));
    }
}
