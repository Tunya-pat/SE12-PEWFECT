package com.example.project.account.service;

import com.example.project.account.dto.AccountDtos.Challenge;
import jakarta.servlet.http.HttpSession;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

@Component
public class OtpChallenges {
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final int LIFETIME_SECONDS = 300;
    private static final int RESEND_SECONDS = 30;
    private static final int MAX_ATTEMPTS = 3;
    private final OtpDelivery delivery;
    private final Map<String, Instant> lastRequests = new HashMap<>();

    public OtpChallenges(OtpDelivery delivery) {
        this.delivery = delivery;
    }

    public Challenge issue(HttpSession session, String purpose, String email, Object payload, boolean deliver) {
        Pending previous = pending(session, purpose);
        Instant now = Instant.now();
        if (previous != null && now.isBefore(previous.issuedAt.plusSeconds(RESEND_SECONDS))) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "กรุณารอ 30 วินาทีก่อนขอรหัสใหม่");
        }
        limitDelivery(purpose + ":" + email, now);
        String code = String.format(Locale.ROOT, "%06d", RANDOM.nextInt(1_000_000));
        String reference = UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT);
        if (deliver) delivery.send(email, purpose, code, reference);
        Pending next = new Pending(email, payload, code, now);
        session.setAttribute(key(purpose), next);
        return new Challenge(reference, next.expiresAt());
    }

    public Challenge resend(HttpSession session, String purpose) {
        Pending previous = pending(session, purpose);
        if (previous == null || Instant.now().isAfter(previous.issuedAt.plusSeconds(900))) throw invalidCode();
        return issue(session, purpose, previous.email, previous.payload, true);
    }

    public Object verify(HttpSession session, String purpose, String code) {
        Pending value = pending(session, purpose);
        if (value == null || value.verified || value.attempts >= MAX_ATTEMPTS || Instant.now().isAfter(value.expiresAt())) {
            throw invalidCode();
        }
        value.attempts++;
        if (!MessageDigest.isEqual(value.code.getBytes(StandardCharsets.US_ASCII), code.getBytes(StandardCharsets.US_ASCII)) || value.payload == null) {
            throw invalidCode();
        }
        value.verified = true;
        return value.payload;
    }

    public Object verifiedPayload(HttpSession session, String purpose) {
        Pending value = pending(session, purpose);
        if (value == null || !value.verified || Instant.now().isAfter(value.expiresAt())) throw invalidCode();
        return value.payload;
    }

    public void clear(HttpSession session, String purpose) {
        session.removeAttribute(key(purpose));
    }

    public void allowRetry(HttpSession session, String purpose) {
        Pending value = pending(session, purpose);
        if (value != null && value.verified) {
            value.verified = false;
            value.attempts--;
        }
    }

    private synchronized void limitDelivery(String key, Instant now) {
        Instant cutoff = now.minusSeconds(RESEND_SECONDS);
        lastRequests.values().removeIf(issued -> !issued.isAfter(cutoff));
        if (lastRequests.containsKey(key) || lastRequests.size() >= 1_000) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "กรุณารอ 30 วินาทีก่อนขอรหัสใหม่");
        }
        lastRequests.put(key, now);
    }

    private Pending pending(HttpSession session, String purpose) {
        return (Pending) session.getAttribute(key(purpose));
    }

    private String key(String purpose) {
        return OtpChallenges.class.getName() + "." + purpose;
    }

    private ResponseStatusException invalidCode() {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, "รหัส OTP ไม่ถูกต้อง หมดอายุ หรือใช้ครบจำนวนครั้งแล้ว");
    }

    private static final class Pending {
        private final String email;
        private final Object payload;
        private final String code;
        private final Instant issuedAt;
        private int attempts;
        private boolean verified;

        private Pending(String email, Object payload, String code, Instant issuedAt) {
            this.email = email;
            this.payload = payload;
            this.code = code;
            this.issuedAt = issuedAt;
        }

        private Instant expiresAt() {
            return issuedAt.plusSeconds(LIFETIME_SECONDS);
        }
    }
}
