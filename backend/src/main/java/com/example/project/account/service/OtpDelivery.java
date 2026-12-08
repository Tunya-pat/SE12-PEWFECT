package com.example.project.account.service;

import java.time.Duration;
import java.util.Map;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.NestedExceptionUtils;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.mail.MailException;
import org.springframework.mail.MailAuthenticationException;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

@Component
class OtpDelivery {
    private static final Logger LOG = LoggerFactory.getLogger(OtpDelivery.class);
    private static final Pattern SMTP_REPLY = Pattern.compile("(?m)^([45]\\d{2})[- ]+([45]\\.\\d{1,3}\\.\\d{1,3})\\b");
    private final RestClient client;
    private final String webhook;
    private final String token;
    private final boolean logLocally;
    private final JavaMailSender mailSender;
    private final String senderEmail;

    OtpDelivery(@Value("${pewfect.otp.webhook:}") String webhook,
                @Value("${pewfect.otp.token:}") String token,
                @Value("${pewfect.otp.log-locally:false}") boolean logLocally,
                JavaMailSender mailSender,
                @Value("${spring.mail.username}") String senderEmail) {
        this.webhook = webhook;
        this.token = token;
        this.logLocally = logLocally;
        this.mailSender = mailSender;
        this.senderEmail = senderEmail;
        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(3));
        factory.setReadTimeout(Duration.ofSeconds(5));
        client = RestClient.builder().requestFactory(factory).build();
    }

    void send(String email, String purpose, String code, String reference) {
        if (!senderEmail.isBlank()) {
            try {
                var message = new SimpleMailMessage();
                message.setFrom(senderEmail);
                message.setTo(email);
                message.setSubject("รหัสยืนยัน OTP จาก Pawfect");
                message.setText("รหัส OTP ของคุณคือ " + code + "\n\n"
                        + "รหัสใช้ได้ภายใน 5 นาที หากคุณไม่ได้ขอรหัสนี้ สามารถละเว้นอีเมลนี้ได้");
                mailSender.send(message);
                return;
            } catch (MailException e) {
                Throwable failure = e;
                if (e instanceof MailSendException sendFailure && sendFailure.getMessageExceptions().length > 0) {
                    failure = sendFailure.getMessageExceptions()[0];
                }
                Throwable cause = NestedExceptionUtils.getMostSpecificCause(failure);
                if (e instanceof MailAuthenticationException) {
                    LOG.warn("OTP email delivery failed (SMTP authentication; reply: {})", smtpReply(cause));
                } else {
                    LOG.warn("OTP email delivery failed ({}; cause: {})",
                            e.getClass().getSimpleName(), cause.getClass().getSimpleName());
                }
            }
        } else if (!webhook.isBlank()) {
            try {
                var response = client.post().uri(webhook).contentType(MediaType.APPLICATION_JSON);
                if (!token.isBlank()) response.headers(headers -> headers.setBearerAuth(token));
                response.body(Map.of("email", email, "purpose", purpose, "code", code, "reference", reference))
                        .retrieve().toBodilessEntity();
                return;
            } catch (RestClientException e) {
                LOG.warn("OTP delivery failed ({})", e.getClass().getSimpleName());
            }
        } else if (logLocally) {
            LOG.info("Local OTP {} [{}]: {}", purpose, reference, code);
            return;
        }
        throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "ระบบส่งรหัส OTP ไม่พร้อมใช้งาน");
    }

    private String smtpReply(Throwable cause) {
        String message = cause.getMessage();
        if (message == null) return "unavailable";
        var reply = SMTP_REPLY.matcher(message);
        return reply.find() ? reply.group(1) + " " + reply.group(2) : "unavailable";
    }
}
