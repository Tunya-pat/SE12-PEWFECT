package com.example.project.account.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.example.project.account.controller.AccountController;
import com.example.project.account.dto.AccountDtos.Code;
import com.example.project.account.dto.AccountDtos.Contact;
import com.example.project.account.dto.AccountDtos.Login;
import com.example.project.account.dto.AccountDtos.PasswordChange;
import com.example.project.account.dto.AccountDtos.PasswordReset;
import com.example.project.account.dto.AccountDtos.Profile;
import com.example.project.account.dto.AccountDtos.ProfileUpdate;
import com.example.project.account.dto.AccountDtos.Signup;
import com.example.project.account.model.ConsentRecord;
import com.example.project.account.model.User;
import com.example.project.account.repository.ConsentRecordRepository;
import com.example.project.account.repository.UserRepository;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.bson.Document;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.IndexOperations;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.server.ResponseStatusException;

class AccountFlowTest {
    private static final String EMAIL = "customer@example.com";
    private static final String PASSWORD = "test-password";
    private static final String HASH = "stored-password-hash";
    private static final Instant NOW = Instant.parse("2026-12-07T03:00:00Z");

    private final UserRepository users = mock(UserRepository.class);
    private final ConsentRecordRepository consents = mock(ConsentRecordRepository.class);
    private final MongoTemplate mongo = mock(MongoTemplate.class);
    private final Passwords passwords = mock(Passwords.class);
    private final OtpDelivery delivery = mock(OtpDelivery.class);
    private final AccountAccess access = new AccountAccess(users);
    private final AccountController controller = new AccountController(
            access, new AccountService(users, consents, mongo, passwords), new OtpChallenges(delivery));
    private final MockHttpServletRequest request = new MockHttpServletRequest();

    // Account TC-01 (U1, U2, U5) ยืนยัน OTP ถูกต้องแล้วเปิดใช้งานบัญชี บันทึกความยินยอม และสร้าง Session
    @Test
    void tc01_signupWithCorrectOtpActivatesAccountAndCreatesSession() {
        when(passwords.encode(PASSWORD)).thenReturn(HASH);
        when(mongo.indexOps(User.class)).thenReturn(mock(IndexOperations.class));
        when(users.insert(any(User.class))).thenAnswer(call -> call.getArgument(0));
        when(mongo.findAndModify(any(), any(), any(FindAndModifyOptions.class), eq(User.class)))
                .thenAnswer(call -> user(call.<Query>getArgument(0)
                        .getQueryObject().getString("id"), "ACTIVE", HASH));

        controller.signup(new Signup(" Test Customer ", " Customer@Example.com ", "089-123-4567",
                PASSWORD, "customer", true, false), request.getSession());
        verifyNoInteractions(mongo, consents);
        String code = sentCode("signup");
        var profile = controller.verifySignup(new Code(code), request);

        var pending = ArgumentCaptor.forClass(User.class);
        verify(users).insert(pending.capture());
        assertThat(pending.getValue().status()).isEqualTo("PENDING");
        assertThat(pending.getValue().passwordHash()).isEqualTo(HASH);
        assertThat(pending.getValue().email()).isEqualTo(EMAIL);
        assertThat(pending.getValue().phone()).isEqualTo("0891234567");
        assertThat(pending.getValue().fullName()).isEqualTo("Test Customer");
        var update = ArgumentCaptor.forClass(Update.class);
        verify(mongo).findAndModify(any(), update.capture(), any(FindAndModifyOptions.class), eq(User.class));
        assertThat(update.getValue().getUpdateObject().get("$set", Document.class))
                .containsEntry("status", "ACTIVE");
        var consent = ArgumentCaptor.forClass(ConsentRecord.class);
        verify(consents, times(2)).save(consent.capture());
        assertThat(consent.getAllValues()).extracting(ConsentRecord::id, ConsentRecord::accepted)
                .containsExactly(tuple(profile.id() + ":TERMS_AND_PRIVACY", true),
                        tuple(profile.id() + ":MARKETING", false));
        when(users.findById(profile.id())).thenReturn(Optional.of(user(profile.id(), "ACTIVE", HASH)));
        assertThat(access.requireUser(request).id()).isEqualTo(profile.id());
    }

    // Account TC-02 (U1, U2) ยืนยัน OTP ผิดต้องได้ 400 โดยไม่มีการสร้างบัญชี
    @Test
    void tc02_signupWithWrongOtpLeavesAccountUncreated() {
        controller.signup(new Signup("Test Customer", EMAIL, "0891234567", PASSWORD,
                "customer", true, false), request.getSession());
        String code = sentCode("signup");
        String wrongCode = code.equals("000000") ? "000001" : "000000";

        assertThat(assertThrows(ResponseStatusException.class,
                () -> controller.verifySignup(new Code(wrongCode), request)).getStatusCode())
                .isEqualTo(HttpStatus.BAD_REQUEST);
        verifyNoInteractions(mongo, consents);
        assertThat(assertThrows(ResponseStatusException.class, () -> access.requireUser(request)).getStatusCode())
                .isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    // Account TC-03 (U3) บัญชีที่ใช้งานได้และรหัสผ่านถูกต้องต้องได้รับโปรไฟล์และ Session
    @Test
    void tc03_loginWithValidCredentialsReturnsProfileAndCreatesSession() {
        User customer = user("customer-1", "ACTIVE", HASH);
        when(users.findByEmailIgnoreCase(EMAIL)).thenReturn(Optional.of(customer));
        when(users.findById(customer.id())).thenReturn(Optional.of(customer));
        when(passwords.matches(PASSWORD, HASH)).thenReturn(true);

        var response = controller.login(new Login(EMAIL, PASSWORD), request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isEqualTo(controller.me(request)).isInstanceOf(Profile.class);
        assertThat(access.requireUser(request)).isEqualTo(customer);
    }

    // Account TC-04 (U3) บัญชีที่ถูกระงับต้องได้ 401 แม้ใช้รหัสผ่านถูกต้อง
    @Test
    void tc04_suspendedAccountCannotLogInWithValidPassword() {
        when(users.findByEmailIgnoreCase(EMAIL)).thenReturn(Optional.of(user("customer-1", "SUSPENDED", HASH)));
        when(passwords.matches(PASSWORD, HASH)).thenReturn(true);

        assertThat(assertThrows(ResponseStatusException.class,
                () -> controller.login(new Login(EMAIL, PASSWORD), request)).getStatusCode())
                .isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(request.getSession(false)).isNull();
    }

    // Account TC-05 (U7) ตั้งรหัสผ่านใหม่ได้หลังยืนยัน OTP และสิทธิ์รีเซ็ตใช้ได้ครั้งเดียว
    @Test
    void tc05_passwordRecoveryRequiresVerifiedOtpAndCanOnlyBeUsedOnce() {
        User customer = user("customer-1", "ACTIVE", HASH);
        when(users.findByEmailIgnoreCase(EMAIL)).thenReturn(Optional.of(customer));
        when(passwords.encode("new-test-password")).thenReturn("new-password-hash");
        when(mongo.findAndModify(any(), any(), any(FindAndModifyOptions.class), eq(User.class)))
                .thenReturn(user(customer.id(), "ACTIVE", "new-password-hash"));
        var session = request.getSession();
        var input = new PasswordReset("new-test-password");

        controller.recover(new Contact(EMAIL), session);
        assertThat(assertThrows(ResponseStatusException.class,
                () -> controller.resetPassword(input, session)).getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        verifyNoInteractions(mongo);

        controller.verifyRecovery(new Code(sentCode("password-reset")), session);
        controller.resetPassword(input, session);

        assertThat(assertThrows(ResponseStatusException.class,
                () -> controller.resetPassword(input, session)).getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        var update = ArgumentCaptor.forClass(Update.class);
        verify(mongo).findAndModify(any(), update.capture(), any(FindAndModifyOptions.class), eq(User.class));
        assertThat(update.getValue().getUpdateObject().get("$set", org.bson.Document.class))
                .containsEntry("passwordHash", "new-password-hash");
    }

    private String sentCode(String purpose) {
        var code = ArgumentCaptor.forClass(String.class);
        verify(delivery).send(eq(EMAIL), eq(purpose), code.capture(), any(String.class));
        return code.getValue();
    }

    // Account TC-08 (U4) แก้โปรไฟล์แล้วบันทึกชื่อ เบอร์ และที่อยู่ของบัญชีที่เข้าสู่ระบบ
    @Test
    void tc08_profileUpdateNormalizesFieldsAndUsesSignedInAccount() {
        var customer = signInCustomer();
        User updated = new User(customer.id(), EMAIL, "0812345678", HASH, "Updated Name", "Updated Address",
                List.of("customer"), "ACTIVE", "LOCAL", null, null, null, NOW, NOW);
        when(mongo.findAndModify(any(), any(), any(FindAndModifyOptions.class), eq(User.class))).thenReturn(updated);

        var profile = controller.updateProfile(new ProfileUpdate(" Updated Name ", "081-234-5678", " Updated Address "), request);

        var query = ArgumentCaptor.forClass(Query.class);
        var update = ArgumentCaptor.forClass(Update.class);
        verify(mongo).findAndModify(query.capture(), update.capture(), any(FindAndModifyOptions.class), eq(User.class));
        assertThat(query.getValue().getQueryObject()).containsEntry("id", customer.id());
        assertThat(update.getValue().getUpdateObject().get("$set", Document.class))
                .containsEntry("fullName", "Updated Name").containsEntry("phone", "0812345678")
                .containsEntry("address", "Updated Address");
        assertThat(profile.fullName()).isEqualTo("Updated Name");
    }

    // Account TC-09 (U8) รหัสเดิมผิดต้องได้ 400 และไม่แก้แฮชรหัสผ่าน
    @Test
    void tc09_wrongCurrentPasswordDoesNotChangePassword() {
        signInCustomer();

        assertThat(assertThrows(ResponseStatusException.class, () -> controller.changePassword(
                new PasswordChange("wrong-password", "new-test-password"), request)).getStatusCode())
                .isEqualTo(HttpStatus.BAD_REQUEST);
        verifyNoInteractions(mongo);
    }

    // Account TC-10 (U8) รหัสเดิมถูกต้องแล้วบันทึกแฮชใหม่และออก Session ใหม่
    @Test
    void tc10_passwordChangeStoresNewHashAndReplacesSession() {
        User customer = signInCustomer();
        var oldSession = request.getSession(false);
        var updated = user(customer.id(), "ACTIVE", "new-password-hash");
        when(passwords.matches(PASSWORD, HASH)).thenReturn(true);
        when(passwords.encode("new-test-password")).thenReturn(updated.passwordHash());
        when(mongo.findAndModify(any(), any(), any(FindAndModifyOptions.class), eq(User.class))).thenReturn(updated);

        controller.changePassword(new PasswordChange(PASSWORD, "new-test-password"), request);

        var update = ArgumentCaptor.forClass(Update.class);
        verify(mongo).findAndModify(any(), update.capture(), any(FindAndModifyOptions.class), eq(User.class));
        assertThat(update.getValue().getUpdateObject().get("$set", Document.class))
                .containsEntry("passwordHash", updated.passwordHash());
        assertThat(request.getSession(false)).isNotSameAs(oldSession);
        when(users.findById(customer.id())).thenReturn(Optional.of(updated));
        assertThat(access.requireUser(request)).isEqualTo(updated);
    }

    private User signInCustomer() {
        User customer = user("customer-1", "ACTIVE", HASH);
        when(users.findById(customer.id())).thenReturn(Optional.of(customer));
        access.signIn(request, customer);
        return customer;
    }

    private static User user(String id, String status, String hash) {
        return new User(id, EMAIL, "0891234567", hash, "Test Customer", "", List.of("customer"),
                status, "LOCAL", null, null, null, NOW, NOW);
    }
}
