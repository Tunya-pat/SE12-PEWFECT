package com.example.project.account.service;

import com.example.project.account.controller.GoogleAccountController;
import com.example.project.account.dto.AccountDtos.Code;
import com.example.project.account.dto.AccountDtos.GoogleSignupDetails;
import com.example.project.account.dto.AccountDtos.Preferences;
import com.example.project.account.dto.AccountDtos.Profile;
import com.example.project.account.model.User;
import java.net.URI;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class GoogleSignupTest {
    private final GoogleOAuth google = mock(GoogleOAuth.class);
    private final AccountService accounts = mock(AccountService.class);
    private final AccountAccess access = mock(AccountAccess.class);
    private final OtpDelivery delivery = mock(OtpDelivery.class);
    private final GoogleAccountController controller = new GoogleAccountController(google, accounts, access,
            new OtpChallenges(delivery));
    private final GoogleOAuth.Identity identity = new GoogleOAuth.Identity("subject", "test@example.com", true, "Test");
    private final MockHttpServletRequest request = new MockHttpServletRequest();

    // Account TC-06 (U1, U2) ผู้สมัครผ่าน Google ต้องยืนยัน OTP และส่งข้อมูลบัญชีก่อนสร้างบัญชี
    @Test
    void createsAnAccountOnlyAfterOtpAndDetails() {
        var code = new AtomicReference<String>();
        doAnswer(call -> { code.set(call.getArgument(2)); return null; }).when(delivery)
                .send(eq(identity.email()), eq("google-signup"), anyString(), anyString());
        when(accounts.findGoogleAccount(identity)).thenReturn(Optional.empty());
        var callback = callback("shop");
        assertEquals(URI.create("/signup/google/verify-otp"), callback.getHeaders().getLocation());
        assertFalse(controller.signupStatus(request).getBody().verified());

        var details = new GoogleSignupDetails("Test User", "0891234567", "example-password");
        assertEquals(HttpStatus.FORBIDDEN, assertThrows(ResponseStatusException.class,
                () -> controller.complete(details, request)).getStatusCode());
        String wrongCode = "000000".equals(code.get()) ? "000001" : "000000";
        assertThrows(ResponseStatusException.class, () -> controller.verify(new Code(wrongCode), request.getSession()));
        verify(accounts, never()).finishGoogleSignup(any(), any());
        verifyNoInteractions(access);

        controller.verify(new Code(code.get()), request.getSession());
        assertTrue(controller.signupStatus(request).getBody().verified());
        verify(accounts, never()).finishGoogleSignup(any(), any());
        var draft = new AccountService.GoogleSignup(identity, "shop", false);
        var user = activeUser("shop");
        var profile = Profile.from(user, "shop", new Preferences(false, false));
        when(accounts.finishGoogleSignup(draft, details)).thenReturn(user);
        when(accounts.profile(user)).thenReturn(profile);
        assertEquals(profile, controller.complete(details, request));
        verify(accounts).finishGoogleSignup(draft, details);
        verify(access).signIn(request, user);
    }

    // Account TC-07 (U3) บัญชี Google เดิมที่ใช้งานได้เข้าสู่ระบบได้โดยไม่ต้องทำขั้นตอน OTP สำหรับสมัครใหม่
    @Test
    void existingGoogleAccountCanStillSignInWithoutSignupOtp() {
        var user = activeUser("customer");
        when(accounts.findGoogleAccount(identity)).thenReturn(Optional.of(user));
        assertEquals(URI.create("/?google=success"), callback(null).getHeaders().getLocation());
        verify(access).signIn(request, user);
        verifyNoInteractions(delivery);
    }

    private org.springframework.http.ResponseEntity<Void> callback(String role) {
        when(google.authorizationUri(anyString(), anyString())).thenAnswer(call ->
                URI.create("https://example.com/?state=" + call.<String>getArgument(0)));
        when(google.identify(eq("google-code"), anyString())).thenReturn(identity);
        var auth = controller.start(new GoogleAccountController.Start(role, role != null, false), request);
        String state = auth.url().getQuery().substring("state=".length());
        return controller.callback("google-code", state, null, request);
    }

    private User activeUser(String role) {
        Instant now = Instant.now();
        return new User("google-subject", identity.email(), "0891234567", "hash", "Test User", "", List.of(role),
                "ACTIVE", "GOOGLE", identity.subject(), null, null, now, now);
    }
}
