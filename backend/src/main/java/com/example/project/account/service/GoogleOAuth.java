package com.example.project.account.service;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.Base64;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.util.UriComponentsBuilder;

@Component
public class GoogleOAuth {
    private static final SecureRandom RANDOM = new SecureRandom();
    private final String clientId;
    private final String clientSecret;
    private final String redirectUri;
    private final RestClient client;

    public GoogleOAuth(@Value("${pewfect.google.client-id:}") String clientId,
                       @Value("${pewfect.google.client-secret:}") String clientSecret,
                       @Value("${pewfect.google.redirect-uri}") String redirectUri) {
        this.clientId = clientId;
        this.clientSecret = clientSecret;
        this.redirectUri = redirectUri;
        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(5));
        factory.setReadTimeout(Duration.ofSeconds(5));
        this.client = RestClient.builder().requestFactory(factory).build();
    }

    public URI authorizationUri(String state, String verifier) {
        if (clientId.isBlank() || clientSecret.isBlank() || redirectUri.isBlank()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "ระบบ Google ยังไม่ได้ตั้งค่า Client ID และ Client Secret");
        }
        return UriComponentsBuilder.fromUriString("https://accounts.google.com/o/oauth2/v2/auth")
                .queryParam("client_id", clientId)
                .queryParam("redirect_uri", redirectUri)
                .queryParam("response_type", "code")
                .queryParam("scope", "openid email profile")
                .queryParam("state", state)
                .queryParam("code_challenge", challenge(verifier))
                .queryParam("code_challenge_method", "S256")
                .queryParam("prompt", "select_account")
                .build().encode().toUri();
    }

    public Identity identify(String code, String verifier) {
        var form = new LinkedMultiValueMap<String, String>();
        form.add("client_id", clientId);
        form.add("client_secret", clientSecret);
        form.add("redirect_uri", redirectUri);
        form.add("grant_type", "authorization_code");
        form.add("code", code);
        form.add("code_verifier", verifier);
        Token token = client.post().uri("https://oauth2.googleapis.com/token")
                .contentType(MediaType.APPLICATION_FORM_URLENCODED).body(form).retrieve().body(Token.class);
        if (token == null || token.accessToken() == null || token.accessToken().isBlank()) throw invalidIdentity();

        Identity identity = client.get().uri("https://openidconnect.googleapis.com/v1/userinfo")
                .headers(headers -> headers.setBearerAuth(token.accessToken())).retrieve().body(Identity.class);
        if (identity == null || !Boolean.TRUE.equals(identity.emailVerified()) || identity.subject() == null ||
                !identity.subject().matches("[A-Za-z0-9_-]{1,255}") || identity.email() == null ||
                identity.email().length() > 254 || !identity.email().contains("@")) throw invalidIdentity();
        return identity;
    }

    public static String randomToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static String challenge(String verifier) {
        try {
            return Base64.getUrlEncoder().withoutPadding().encodeToString(
                    MessageDigest.getInstance("SHA-256").digest(verifier.getBytes(StandardCharsets.US_ASCII)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }

    private ResponseStatusException invalidIdentity() {
        return new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Google ไม่สามารถยืนยันอีเมลของบัญชีนี้ได้");
    }

    private record Token(@JsonProperty("access_token") String accessToken) {}

    public record Identity(@JsonProperty("sub") String subject, String email,
                           @JsonProperty("email_verified") Boolean emailVerified, String name) {}
}
