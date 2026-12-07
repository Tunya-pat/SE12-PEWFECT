package com.example.project.domain.payment.verification;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * สิ่งที่ Slip Verification Service อ่านได้จากสลิป (ยังไม่ตัดสินว่าผ่านหรือไม่)
 * readable = false → อ่านไม่ได้ (ไม่ใช่สลิป / ไม่พบ QR / ภาพไม่ชัด) พร้อม failureReason
 */
public record SlipReadResult(
    boolean readable,
    String provider,
    String transactionReference,
    BigDecimal amount,
    String receiverAccount,
    String receiverName,
    LocalDateTime transferredAt,
    String failureReason
) {
    public static SlipReadResult unreadable(String provider, String reason) {
        return new SlipReadResult(false, provider, null, null, null, null, null, reason);
    }
}
