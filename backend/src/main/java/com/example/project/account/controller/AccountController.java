package com.example.project.account.controller;

import com.example.project.account.dto.AccountDtos.*;
import com.example.project.account.model.User;
import com.example.project.account.service.AccountAccess;
import com.example.project.account.service.AccountService;
import com.example.project.account.service.OtpChallenges;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/account")
public class AccountController {
    private static final String SIGNUP = "signup";
    private static final String RESET = "password-reset";
    private final AccountAccess access;
    private final AccountService accounts;
    private final OtpChallenges otp;

    public AccountController(AccountAccess access, AccountService accounts, OtpChallenges otp) {
        this.access = access;
        this.accounts = accounts;
        this.otp = otp;
    }

    @PostMapping("/signup")
    public Challenge signup(@Valid @RequestBody Signup input, HttpSession session) {
        synchronized (session) {
            AccountService.SignupDraft draft = accounts.prepareSignup(input);
            return otp.issue(session, SIGNUP, draft.user().email(), draft, true);
        }
    }

    @PostMapping("/signup/resend")
    public Challenge resend(HttpSession session) {
        synchronized (session) {
            return otp.resend(session, SIGNUP);
        }
    }

    @PostMapping("/signup/verify")
    @ResponseStatus(HttpStatus.CREATED)
    public Profile verifySignup(@Valid @RequestBody Code input, HttpServletRequest request) {
        HttpSession session = request.getSession();
        synchronized (session) {
            var draft = (AccountService.SignupDraft) otp.verify(session, SIGNUP, input.code());
            try {
                return signIn(accounts.finishSignup(draft), request);
            } catch (RuntimeException e) {
                otp.allowRetry(session, SIGNUP);
                throw e;
            }
        }
    }

    @PostMapping("/login")
    public Profile login(@Valid @RequestBody Login input, HttpServletRequest request) {
        return signIn(accounts.authenticate(input), request);
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session != null) session.invalidate();
    }

    @GetMapping("/me")
    public Profile me(HttpServletRequest request) {
        return accounts.profile(access.requireUser(request));
    }

    @PutMapping("/me")
    public Profile updateProfile(@Valid @RequestBody ProfileUpdate input, HttpServletRequest request) {
        return accounts.profile(accounts.updateProfile(access.requireUser(request), input));
    }

    @PutMapping("/me/preferences")
    public Preferences preferences(@RequestBody Preferences input, HttpServletRequest request) {
        return accounts.updatePreferences(access.requireUser(request), input);
    }

    @PutMapping("/me/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void changePassword(@Valid @RequestBody PasswordChange input, HttpServletRequest request) {
        User updated = accounts.changePassword(access.requireUser(request), input);
        access.signIn(request, updated);
    }

    @PostMapping("/recovery")
    public Challenge recover(@Valid @RequestBody Contact input, HttpSession session) {
        synchronized (session) {
            User user = accounts.recoveryAccount(input.email()).orElse(null);
            return otp.issue(session, RESET, AccountService.normalizeEmail(input.email()), user, user != null);
        }
    }

    @PostMapping("/recovery/verify")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void verifyRecovery(@Valid @RequestBody Code input, HttpSession session) {
        synchronized (session) {
            otp.verify(session, RESET, input.code());
        }
    }

    @PostMapping("/recovery/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void resetPassword(@Valid @RequestBody PasswordReset input, HttpSession session) {
        synchronized (session) {
            User user = (User) otp.verifiedPayload(session, RESET);
            if (accounts.recoveryAccount(user.email()).filter(current -> current.id().equals(user.id())).isEmpty()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "บัญชีนี้ไม่สามารถรีเซ็ตรหัสผ่านได้");
            }
            accounts.replacePassword(user, input.password());
            otp.clear(session, RESET);
        }
    }

    private Profile signIn(User user, HttpServletRequest request) {
        Profile profile = accounts.profile(user);
        access.signIn(request, user);
        return profile;
    }
}
