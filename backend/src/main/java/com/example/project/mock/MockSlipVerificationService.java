package com.example.project.mock;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.Locale;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import com.example.project.domain.payment.verification.SlipReadRequest;
import com.example.project.domain.payment.verification.SlipReadResult;
import com.example.project.domain.payment.verification.SlipVerificationService;

/**
 * ⚠️ MOCK — จำลองบริการตรวจสลิป
 * ผลขึ้นกับ "ชื่อไฟล์" ที่อัปโหลด (ใช้ทดสอบทุกกรณีได้โดยไม่ต้องมีสลิปจริง):
 *   มีคำว่า unreadable → อ่านไม่ได้ (INCONCLUSIVE)
 *   มีคำว่า error      → บริการล่ม (ERROR)
 *   มีคำว่า mismatch   → ยอดในสลิปน้อยกว่ายอดที่ต้องชำระ ฿10
 *   มีคำว่า wrongacct  → โอนเข้าบัญชีอื่น
 *   อื่นๆ               → อ่านได้ ยอดตรง โอนเข้าบัญชี Pawfect
 * เลขอ้างอิงธุรกรรม = hash ของเนื้อไฟล์ → อัปโหลดไฟล์เดิมซ้ำ = สลิปซ้ำ (เหมือนของจริง)
 */
@Component
@ConditionalOnProperty(name = "app.slip-verification.provider", havingValue = "mock", matchIfMissing = true)
public class MockSlipVerificationService implements SlipVerificationService {
    static final String PROVIDER = "MOCK";

    private final String pawfectAccount;
    private final String pawfectName;

    public MockSlipVerificationService(@Value("${app.platform-bank.account-no}") String pawfectAccount,
                                       @Value("${app.platform-bank.account-name}") String pawfectName) {
        this.pawfectAccount = pawfectAccount;
        this.pawfectName = pawfectName;
    }

    @Override
    public SlipReadResult read(SlipReadRequest request) {
        String name = request.originalFilename() == null ? "" : request.originalFilename().toLowerCase(Locale.ROOT);
        if (name.contains("error")) throw new IllegalStateException("Mock: บริการตรวจสลิปไม่ตอบสนอง (timeout)");
        if (name.contains("unreadable")) return SlipReadResult.unreadable(PROVIDER, "ไม่พบ QR Code ในภาพ หรือภาพไม่ชัดเจน");

        BigDecimal amount = name.contains("mismatch") ? request.expectedAmount().subtract(BigDecimal.TEN) : request.expectedAmount();
        String account = name.contains("wrongacct") ? "xxx-x-x5555-x" : mask(pawfectAccount);
        String receiver = name.contains("wrongacct") ? "นาย ทดสอบ บัญชีอื่น" : pawfectName;
        return new SlipReadResult(true, PROVIDER, "MOCK" + sha256(request.image()).substring(0, 20).toUpperCase(Locale.ROOT),
            amount, account, receiver, LocalDateTime.now().withSecond(0).withNano(0), null);
    }

    /** บริการจริงมักส่งเลขบัญชีแบบปิดบางหลัก เช่น xxx-x-x6789-x */
    static String mask(String account) {
        String digits = account.replaceAll("\\D", "");
        return "xxx-x-x" + digits.substring(Math.max(0, digits.length() - 5), digits.length() - 1) + "-x";
    }

    private static String sha256(byte[] data) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(data));
        } catch (NoSuchAlgorithmException e) {
            return HexFormat.of().formatHex(new String(data, StandardCharsets.ISO_8859_1).getBytes(StandardCharsets.UTF_8));
        }
    }
}
