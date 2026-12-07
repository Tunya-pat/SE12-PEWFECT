package com.example.project.account.controller;

import com.example.project.account.dto.AccountDtos.Challenge;
import com.example.project.account.dto.AccountDtos.Code;
import com.example.project.account.dto.AccountDtos.GoogleSignupDetails;
import com.example.project.account.dto.AccountDtos.Profile;
import com.example.project.account.service.AccountAccess;
import com.example.project.account.service.AccountService;
import com.example.project.account.service.GoogleOAuth;
import com.example.project.account.service.OtpChallenges;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;
import java.net.URI;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/account/google")
public class GoogleAccountController {
    private static final Logger LOG = LoggerFactory.getLogger(GoogleAccountController.class);
    private static final String FLOW = GoogleAccountController.class.getName();
    private static final String SIGNUP = "google-signup";
    private final GoogleOAuth google;
    private final AccountService accounts;
    private final AccountAccess access;
    private final OtpChallenges otp;

    public GoogleAccountController(GoogleOAuth google, AccountService accounts, AccountAccess access, OtpChallenges otp) {
        this.google = google;
        this.accounts = accounts;
        this.access = access;
        this.otp = otp;
    }

    public record Start(@Pattern(regexp = "customer|shop") String role, boolean consent, boolean marketingConsent) {}
    public record Authorization(URI url) {}
    public record SignupStatus(String email, Challenge challenge, boolean verified) {}
    private record Flow(String state, String verifier, String role, boolean marketingConsent, Instant expiresAt) {}
    private record Registration(AccountService.GoogleSignup draft, Challenge challenge, Instant verifiedUntil) {}

    @PostMapping("/start")
    public Authorization start(@Valid @RequestBody Start input, HttpServletRequest request) {
        if (input.role() != null && !input.consent()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "กรุณายอมรับข้อตกลงและนโยบายข้อมูลส่วนบุคคล");
        }
        String state = GoogleOAuth.randomToken();
        String verifier = GoogleOAuth.randomToken();
        URI url = google.authorizationUri(state, verifier);
        request.getSession().setAttribute(FLOW, new Flow(state, verifier, input.role(), input.marketingConsent(), Instant.now().plusSeconds(600)));
        return new Authorization(url);
    }

    @GetMapping("/callback")
    public ResponseEntity<Void> callback(@RequestParam(required = false) String code,
                                         @RequestParam(required = false) String state,
                                         @RequestParam(required = false) String error,
                                         HttpServletRequest request) {
        Flow flow = consumeFlow(request.getSession(false), state);
        if (flow == null) return redirect("expired");
        if (error != null || code == null || code.isBlank()) return redirect("cancelled");
        try {
            var identity = google.identify(code, flow.verifier());
            var user = accounts.findGoogleAccount(identity).orElse(null);
            if (AccountAccess.isActive(user)) {
                access.signIn(request, user);
                return redirect("success");
            }
            if (flow.role() == null) return redirect("signup_required");
            var draft = new AccountService.GoogleSignup(identity, flow.role(), flow.marketingConsent());
            HttpSession session = request.getSession();
            synchronized (session) {
                Challenge challenge = otp.issue(session, SIGNUP, AccountService.normalizeEmail(identity.email()), draft, true);
                session.setAttribute(SIGNUP, new Registration(draft, challenge, null));
            }
            return redirectTo("/signup/google/verify-otp");
        } catch (ResponseStatusException e) {
            return redirect(switch (e.getStatusCode().value()) {
                case 401 -> "unverified_email";
                case 403 -> "blocked";
                case 404 -> "signup_required";
                case 409 -> "email_exists";
                case 429 -> "otp_throttled";
                case 503 -> "otp_unavailable";
                default -> "failed";
            });
        } catch (DataAccessException e) {
            LOG.warn("Google sign-in could not access the account database ({})", e.getClass().getSimpleName());
            return redirect("database_unavailable");
        } catch (RestClientResponseException e) {
            LOG.warn("Google OAuth endpoint returned HTTP {}", e.getStatusCode().value());
            return redirect(e.getStatusCode().is4xxClientError() ? "google_rejected" : "google_unavailable");
        } catch (RestClientException e) {
            LOG.warn("Google OAuth endpoint could not be reached or read ({})", e.getClass().getSimpleName());
            return redirect("google_unavailable");
        }
    }

    @GetMapping("/signup")
    public ResponseEntity<SignupStatus> signupStatus(HttpServletRequest request) {
        Registration registration = registration(request.getSession(false));
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(new SignupStatus(
                registration.draft().identity().email(), registration.challenge(), registration.verifiedUntil() != null));
    }

    @PostMapping("/signup/resend")
    public Challenge resend(HttpSession session) {
        synchronized (session) {
            Registration registration = registration(session);
            if (registration.verifiedUntil() != null) throw expiredRegistration();
            Challenge challenge = otp.resend(session, SIGNUP);
            session.setAttribute(SIGNUP, new Registration(registration.draft(), challenge, null));
            return challenge;
        }
    }

    @PostMapping("/signup/verify")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void verify(@Valid @RequestBody Code input, HttpSession session) {
        synchronized (session) {
            Registration registration = registration(session);
            otp.verify(session, SIGNUP, input.code());
            session.setAttribute(SIGNUP, new Registration(registration.draft(), registration.challenge(),
                    Instant.now().plusSeconds(600)));
            otp.clear(session, SIGNUP);
        }
    }

    @PostMapping("/signup/complete")
    @ResponseStatus(HttpStatus.CREATED)
    public Profile complete(@Valid @RequestBody GoogleSignupDetails details, HttpServletRequest request) {
        HttpSession session = request.getSession();
        synchronized (session) {
            Registration registration = registration(session);
            if (registration.verifiedUntil() == null) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "กรุณายืนยันรหัส OTP ก่อนสมัครสมาชิก");
            }
            var user = accounts.finishGoogleSignup(registration.draft(), details);
            Profile profile = accounts.profile(user);
            access.signIn(request, user);
            return profile;
        }
    }

    private Registration registration(HttpSession session) {
        if (session == null || !(session.getAttribute(SIGNUP) instanceof Registration registration)) throw expiredRegistration();
        Instant deadline = registration.verifiedUntil() != null ? registration.verifiedUntil() :
                registration.challenge().expiresAt().plusSeconds(600);
        if (!Instant.now().isBefore(deadline)) throw expiredRegistration();
        return registration;
    }

    private ResponseStatusException expiredRegistration() {
        return new ResponseStatusException(HttpStatus.GONE, "ขั้นตอนสมัครด้วย Google หมดอายุ กรุณาเริ่มใหม่");
    }

    private Flow consumeFlow(HttpSession session, String state) {
        if (session == null) return null;
        synchronized (session) {
            if (!(session.getAttribute(FLOW) instanceof Flow flow) || !flow.state().equals(state)) return null;
            session.removeAttribute(FLOW);
            return Instant.now().isBefore(flow.expiresAt()) ? flow : null;
        }
    }

    private ResponseEntity<Void> redirect(String status) {
        return redirectTo("/?google=" + status);
    }

    private ResponseEntity<Void> redirectTo(String path) {
        return ResponseEntity.status(HttpStatus.SEE_OTHER).location(URI.create(path))
                .header("Referrer-Policy", "no-referrer").build();
    }
}
