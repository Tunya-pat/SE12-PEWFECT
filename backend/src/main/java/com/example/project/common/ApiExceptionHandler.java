package com.example.project.common;

import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.server.ResponseStatusException;

/**
 * ส่งข้อผิดพลาดกลับเป็น JSON { "message": "..." } เพื่อให้หน้าเว็บนำข้อความภาษาไทยไปแสดงได้ทันที
 */
@RestControllerAdvice(basePackages = {
    "com.example.project.chat",
    "com.example.project.diary",
    "com.example.project.review",
    "com.example.project.servicestatus"
})
public class ApiExceptionHandler {

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String, String>> handleStatus(ResponseStatusException ex) {
        String message = ex.getReason() != null ? ex.getReason() : "เกิดข้อผิดพลาด";
        return ResponseEntity.status(ex.getStatusCode()).body(Map.of("message", message));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, String>> handleValidation(MethodArgumentNotValidException ex) {
        return ResponseEntity.badRequest().body(Map.of("message", "ข้อมูลไม่ครบหรือไม่ถูกต้อง"));
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<Map<String, String>> handleTooLarge(MaxUploadSizeExceededException ex) {
        return ResponseEntity.status(HttpStatus.PAYLOAD_TOO_LARGE)
                .body(Map.of("message", "ไฟล์มีขนาดใหญ่เกินไป (สูงสุด 50 MB)"));
    }
}
