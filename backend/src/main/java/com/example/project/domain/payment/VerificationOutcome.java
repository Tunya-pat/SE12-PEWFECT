package com.example.project.domain.payment;

/**
 * ผลการตัดสินสลิป 1 ใบ (จาก SlipChecker)
 *  VERIFIED     → ยืนยันการชำระอัตโนมัติ
 *  MISMATCH     → ปฏิเสธอัตโนมัติ (rejectionReason บอกลูกค้าว่าผิดตรงไหน)
 *  INCONCLUSIVE / ERROR → ส่งให้ admin ตรวจ (failureReason)
 */
public record VerificationOutcome(
    VerificationStatus status,
    String provider,
    String transactionReference,
    VerificationResult result,
    String failureReason,
    String rejectionReason
) {}
