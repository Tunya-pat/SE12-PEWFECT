package com.example.project.payment.service;

import java.math.BigDecimal;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import com.example.project.payment.verification.SlipReadRequest;
import com.example.project.payment.verification.SlipReadResult;
import com.example.project.payment.verification.SlipVerificationService;
import com.example.project.payment.model.VerificationOutcome;
import com.example.project.payment.model.VerificationStatus;
import com.example.project.payment.model.VerificationResult;



/**
 * กฎตัดสินสลิปของ Pawfect (ไม่ขึ้นกับผู้ให้บริการตรวจสลิป)
 * 1) อ่านไม่ได้ → INCONCLUSIVE   2) บริการล่ม → ERROR   (ทั้งคู่ให้ admin ตรวจ)
 * 3) โอนเข้าบัญชีอื่น / ยอดไม่ตรง → MISMATCH (ปฏิเสธอัตโนมัติ)
 * 4) ผ่านทุกข้อ → VERIFIED (การเช็กสลิปซ้ำทำตอนจองเลขอ้างอิงใน PaymentService)
 */
@Component
public class SlipChecker {
    private static final Logger log = LoggerFactory.getLogger(SlipChecker.class);

    private final SlipVerificationService provider;
    private final String pawfectAccount;

    public SlipChecker(SlipVerificationService provider, @Value("${app.platform-bank.account-no}") String pawfectAccount) {
        this.provider = provider;
        this.pawfectAccount = pawfectAccount;
    }

    public VerificationOutcome check(byte[] image, String contentType, String originalFilename, BigDecimal expectedAmount) {
        SlipReadResult read;
        try {
            read = provider.read(new SlipReadRequest(image, contentType, originalFilename, expectedAmount));
        } catch (RuntimeException e) {
            log.warn("Slip verification service failed: {}", e.getMessage());
            return new VerificationOutcome(VerificationStatus.ERROR, null, null, null,
                "ระบบตรวจสลิปอัตโนมัติไม่พร้อมใช้งาน — ส่งให้เจ้าหน้าที่ตรวจสอบ", null);
        }
        return decide(read, expectedAmount, pawfectAccount);
    }

    public static VerificationOutcome decide(SlipReadResult read, BigDecimal expectedAmount, String pawfectAccount) {
        if (read == null || !read.readable()) {
            String reason = read == null || read.failureReason() == null ? "อ่านข้อมูลจากสลิปไม่ได้" : read.failureReason();
            return new VerificationOutcome(VerificationStatus.INCONCLUSIVE, read == null ? null : read.provider(), null, null,
                reason + " — ส่งให้เจ้าหน้าที่ตรวจสอบ", null);
        }
        boolean destinationOk = accountMatches(pawfectAccount, read.receiverAccount());
        var result = new VerificationResult(read.amount(), read.receiverAccount(), destinationOk);
        if (read.transactionReference() == null || read.transactionReference().isBlank() || read.amount() == null) {
            return new VerificationOutcome(VerificationStatus.INCONCLUSIVE, read.provider(), null, result,
                "สลิปไม่มีเลขอ้างอิงหรือยอดเงิน — ส่งให้เจ้าหน้าที่ตรวจสอบ", null);
        }
        if (!destinationOk) {
            return new VerificationOutcome(VerificationStatus.MISMATCH, read.provider(), read.transactionReference(), result, null,
                "บัญชีผู้รับในสลิปไม่ใช่บัญชีของ Pawfect กรุณาโอนเข้าบัญชีกลางของแพลตฟอร์มเท่านั้น");
        }
        if (read.amount().compareTo(expectedAmount) != 0) {
            return new VerificationOutcome(VerificationStatus.MISMATCH, read.provider(), read.transactionReference(), result, null,
                "ยอดโอนในสลิปไม่ตรงกับยอดที่ต้องชำระ (พบยอด ฿" + read.amount().toPlainString()
                    + " จากยอดที่กำหนด ฿" + expectedAmount.toPlainString() + ")");
        }
        return new VerificationOutcome(VerificationStatus.VERIFIED, read.provider(), read.transactionReference(), result, null, null);
    }

    /**
     * เทียบเลขบัญชีที่อาจถูกปิดบางหลัก (x) จากหลักขวาสุด — ต้องเทียบได้อย่างน้อย 4 หลัก
     * เช่น บัญชี 1234567890 ตรงกับ xxx-x-x6789-x
     */
    public static boolean accountMatches(String expected, String actual) {
        if (expected == null || actual == null) return false;
        String e = expected.replaceAll("[^0-9]", "");
        String a = actual.replaceAll("[^0-9xX]", "");
        if (a.length() != e.length()) return false;
        int compared = 0;
        for (int i = 0; i < a.length(); i++) {
            char c = a.charAt(i);
            if (c == 'x' || c == 'X') continue;
            if (c != e.charAt(i)) return false;
            compared++;
        }
        return compared >= 4;
    }
}
