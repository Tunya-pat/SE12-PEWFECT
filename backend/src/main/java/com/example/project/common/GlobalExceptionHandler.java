package com.example.project.common;

import com.example.project.shop.ShopPaymentController;
import java.util.LinkedHashMap;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.HttpMediaTypeNotSupportedException;

/**
 * แปลง error ของระบบชำระเงิน (S5) เป็นรูปแบบ ApiError
 * จำกัดเฉพาะ controller ของ S5 เพื่อไม่ไปรับ error ของระบบอื่นในทีม (ระบบอื่นใช้ ApiExceptionHandler)
 */
@RestControllerAdvice(basePackages = {
    "com.example.project.customer",
    "com.example.project.admin.payout",
    "com.example.project.admin.review",
    "com.example.project.admin.policy",
    "com.example.project.promotion"
}, assignableTypes = ShopPaymentController.class)
public class GlobalExceptionHandler {
    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(ApiException.class)
    public ResponseEntity<ApiError> handleApi(ApiException e) {
        return ResponseEntity.status(e.getStatus()).body(ApiError.of(e.getStatus().value(), e.getCode(), e.getMessage(), null));
    }

    /** @Valid ไม่ผ่าน → 400 พร้อมรายการช่องที่ผิด */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiError> handleValidation(MethodArgumentNotValidException e) {
        Map<String, String> fields = new LinkedHashMap<>();
        e.getBindingResult().getFieldErrors().forEach(f -> fields.putIfAbsent(f.getField(), f.getDefaultMessage()));
        return ResponseEntity.badRequest().body(ApiError.of(400, "VALIDATION_FAILED", "ข้อมูลไม่ถูกต้อง", fields));
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class})
    public ResponseEntity<ApiError> handleUnreadable(Exception e) {
        return ResponseEntity.badRequest().body(ApiError.of(400, "BAD_REQUEST", "รูปแบบข้อมูลที่ส่งมาไม่ถูกต้อง", null));
    }

    /** ไม่ได้ส่งช่องที่จำเป็น เช่น ไฟล์สลิป หรือ paymentType */
    @ExceptionHandler(MissingServletRequestPartException.class)
    public ResponseEntity<ApiError> handleMissingPart(MissingServletRequestPartException e) {
        return ResponseEntity.badRequest().body(ApiError.of(400, "VALIDATION_FAILED", "ข้อมูลไม่ครบ",
            Map.of(e.getRequestPartName(), "จำเป็นต้องระบุ")));
    }

    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<ApiError> handleMissingParam(MissingServletRequestParameterException e) {
        return ResponseEntity.badRequest().body(ApiError.of(400, "VALIDATION_FAILED", "ข้อมูลไม่ครบ",
            Map.of(e.getParameterName(), "จำเป็นต้องระบุ")));
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ApiError> handleTooLarge(MaxUploadSizeExceededException e) {
        return ResponseEntity.status(HttpStatus.PAYLOAD_TOO_LARGE).body(ApiError.of(413, "SLIP_TOO_LARGE", "ไฟล์มีขนาดเกิน 5 MB", null));
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<ApiError> handleMediaType(HttpMediaTypeNotSupportedException e) {
        return ResponseEntity.status(HttpStatus.UNSUPPORTED_MEDIA_TYPE).body(ApiError.of(415, "UNSUPPORTED_MEDIA_TYPE", "รูปแบบการส่งข้อมูลไม่ถูกต้อง", null));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiError> handleOther(Exception e) {
        log.error("Unexpected error", e);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
            .body(ApiError.of(500, "INTERNAL_ERROR", "เกิดข้อผิดพลาดในระบบ กรุณาลองใหม่อีกครั้ง", null));
    }
}
