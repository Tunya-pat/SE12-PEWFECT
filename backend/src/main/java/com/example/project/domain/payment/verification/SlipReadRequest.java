package com.example.project.domain.payment.verification;

import java.math.BigDecimal;

/**
 * ข้อมูลที่ส่งให้ Slip Verification Service อ่าน
 * expectedAmount / originalFilename ใช้เฉพาะ Mock (บริการจริงอ่านจากรูปสลิปอย่างเดียว)
 */
public record SlipReadRequest(byte[] image, String contentType, String originalFilename, BigDecimal expectedAmount) {}
