package com.example.project.account.service;

import com.example.project.account.dto.AccountDtos.*;
import com.example.project.account.model.ConsentRecord;
import com.example.project.account.model.User;
import com.example.project.account.repository.ConsentRecordRepository;
import com.example.project.account.repository.UserRepository;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import static org.springframework.data.domain.Sort.Direction.ASC;

@Service
public class AccountService {
    private final UserRepository users;
    private final ConsentRecordRepository consents;
    private final MongoTemplate mongo;
    private final Passwords passwords;
    private final String dummyPassword;
    private volatile boolean emailIndexReady;

    public AccountService(UserRepository users, ConsentRecordRepository consents, MongoTemplate mongo, Passwords passwords) {
        this.users = users;
        this.consents = consents;
        this.mongo = mongo;
        this.passwords = passwords;
        this.dummyPassword = passwords.encode(UUID.randomUUID().toString());
    }

    public record SignupDraft(User user, boolean marketingConsent) {}
    public record GoogleSignup(GoogleOAuth.Identity identity, String role, boolean marketingConsent) {}

    public SignupDraft prepareSignup(Signup signup) {
        String email = normalizeEmail(signup.email());
        if (users.findByEmailIgnoreCase(email).isPresent()) throw emailConflict();
        Instant now = Instant.now();
        User user = new User(UUID.randomUUID().toString(), email, normalizePhone(signup.phone()),
                passwords.encode(signup.password()), signup.fullName().trim(), "", List.of(signup.role()),
                "PENDING", "LOCAL", null, null, null, now, now);
        return new SignupDraft(user, signup.marketingConsent());
    }

    public User finishSignup(SignupDraft draft) {
        return finishSignup(draft, new Update());
    }

    private User finishSignup(SignupDraft draft, Update activation) {
        ensureEmailIndex();
        User user = users.findById(draft.user().id()).orElse(null);
        if (AccountAccess.isActive(user)) return user;
        try {
            if (user == null) user = users.insert(draft.user());
        } catch (DuplicateKeyException e) {
            throw emailConflict();
        }
        saveConsent(user.id(), "TERMS_AND_PRIVACY", true);
        saveConsent(user.id(), "MARKETING", draft.marketingConsent());
        return modify(byId(user).addCriteria(Criteria.where("status").is("PENDING")), activation.set("status", "ACTIVE"));
    }

    public User authenticate(Login input) {
        User user = users.findByEmailIgnoreCase(normalizeEmail(input.email())).orElse(null);
        String hash = user != null && user.passwordHash() != null ? user.passwordHash() : dummyPassword;
        if (!passwords.matches(input.password(), hash) || !AccountAccess.isActive(user)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "อีเมลหรือรหัสผ่านไม่ถูกต้อง หรือบัญชีถูกระงับ");
        }
        return user;
    }

    public Optional<User> findGoogleAccount(GoogleOAuth.Identity identity) {
        String id = "google-" + identity.subject();
        User existing = users.findById(id).orElse(null);
        if (existing == null) existing = users.findByAuthProviderAndProviderUserId("GOOGLE", identity.subject()).orElse(null);
        if (existing != null && (!(AccountAccess.isActive(existing) || "PENDING".equals(existing.status())) || !"GOOGLE".equals(existing.authProvider()) ||
                !identity.subject().equals(existing.providerUserId()) || AccountAccess.role(existing).equals("admin"))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
        String existingId = existing == null ? null : existing.id();
        if (!AccountAccess.isActive(existing) && users.findByEmailIgnoreCase(normalizeEmail(identity.email()))
                .filter(owner -> !owner.id().equals(existingId)).isPresent()) throw emailConflict();
        return Optional.ofNullable(existing);
    }

    public User finishGoogleSignup(GoogleSignup signup, GoogleSignupDetails details) {
        var identity = signup.identity();
        User existing = findGoogleAccount(identity).orElse(null);
        if (AccountAccess.isActive(existing)) return existing;
        String id = existing == null ? "google-" + identity.subject() : existing.id();
        String email = normalizeEmail(identity.email());
        String name = details.fullName().trim();
        String phone = normalizePhone(details.phone());
        String hash = passwords.encode(details.password());
        List<String> roles = List.of(signup.role());
        Instant now = Instant.now();
        User draft = new User(id, email, phone, hash, name, "", roles, "PENDING", "GOOGLE",
                identity.subject(), null, null, now, now);
        try {
            return finishSignup(new SignupDraft(draft, signup.marketingConsent()), new Update()
                    .set("email", email).set("phone", phone).set("passwordHash", hash).set("fullName", name).set("roles", roles));
        } catch (DuplicateKeyException e) {
            throw emailConflict();
        }
    }

    public Optional<User> recoveryAccount(String email) {
        return users.findByEmailIgnoreCase(normalizeEmail(email))
                .filter(AccountAccess::isActive).filter(user -> user.passwordHash() != null);
    }

    public Profile profile(User user) {
        return Profile.from(user, AccountAccess.role(user), new Preferences(
                consent(user.id(), "SERVICE_NOTIFICATIONS"), consent(user.id(), "MARKETING")));
    }

    public User updateProfile(User user, ProfileUpdate input) {
        return modify(byId(user), new Update().set("fullName", input.fullName().trim())
                .set("phone", normalizePhone(input.phone())).set("address", input.address() == null ? "" : input.address().trim()));
    }

    public ProfileImageUpdate updateProfileImage(User user, MultipartFile file) {
        User.ProfileImage image = ProfileImages.read(file);
        Query query = byId(user).addCriteria(Criteria.where("status").is(user.status())
                .and("authVersion").is(user.authVersion()).and("passwordHash").is(user.passwordHash()));
        modify(query, new Update().set("profileImage", image));
        return new ProfileImageUpdate(image.url());
    }

    public Preferences updatePreferences(User user, Preferences input) {
        saveConsent(user.id(), "SERVICE_NOTIFICATIONS", input.serviceNotifications());
        saveConsent(user.id(), "MARKETING", input.marketingConsent());
        return input;
    }

    public User changePassword(User user, PasswordChange input) {
        if (!passwords.matches(input.currentPassword(), user.passwordHash())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "รหัสผ่านปัจจุบันไม่ถูกต้อง");
        }
        return replacePassword(user, input.password());
    }

    public User replacePassword(User user, String password) {
        return modify(byId(user).addCriteria(Criteria.where("passwordHash").is(user.passwordHash())
                        .and("status").is(user.status()).and("authVersion").is(user.authVersion())),
                new Update().set("passwordHash", passwords.encode(password)));
    }

    public void initializeAdmin(String email, String password) {
        if (email.isBlank() && password.isBlank()) return;
        if (!email.contains("@") || password.isBlank() || password.length() < 12 || password.length() > 128) {
            throw new IllegalArgumentException("Configure an admin email and a password of 12–128 characters");
        }
        ensureEmailIndex();
        String normalized = normalizeEmail(email);
        User existing = users.findByEmailIgnoreCase(normalized).orElse(null);
        if (existing != null) {
            if (!AccountAccess.role(existing).equals("admin")) throw new IllegalStateException("Bootstrap email already belongs to a non-admin account");
            return;
        }
        Instant now = Instant.now();
        users.insert(new User(null, normalized, "", passwords.encode(password), "Pawfect Admin", "",
                List.of("admin"), "ACTIVE", "LOCAL", null, null, null, now, now));
    }

    public User createSupportStaff(String name, String email, String phone, String password, boolean active) {
        ensureEmailIndex();
        Instant now = Instant.now();
        try {
            return users.insert(new User(null, normalizeEmail(email), normalizePhone(phone), passwords.encode(password),
                    name.trim(), "", List.of("SUPPORT_STAFF"), active ? "ACTIVE" : "SUSPENDED",
                    "LOCAL", null, null, null, now, now));
        } catch (DuplicateKeyException e) {
            throw emailConflict();
        }
    }

    public User setStaffActive(String id, boolean active) {
        return modify(Query.query(Criteria.where("id").is(id).and("roles").is("SUPPORT_STAFF")),
                new Update().set("status", active ? "ACTIVE" : "SUSPENDED")
                        .set("authVersion", UUID.randomUUID().toString()));
    }

    public boolean loginOtpEnabled(User user) {
        return AccountAccess.role(user).equals("admin") &&
                mongo.exists(byId(user).addCriteria(Criteria.where("loginOtpEnabled").is(true)), User.class);
    }

    public void checkCurrentPassword(User user, String password) {
        if (!passwords.matches(password, user.passwordHash())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "รหัสผ่านปัจจุบันไม่ถูกต้อง");
        }
    }

    public User setLoginOtp(User user, String password, boolean enabled) {
        checkCurrentPassword(user, password);
        return modify(byId(user).addCriteria(Criteria.where("passwordHash").is(user.passwordHash())
                        .and("authVersion").is(user.authVersion())),
                new Update().set("loginOtpEnabled", enabled).set("authVersion", UUID.randomUUID().toString()));
    }

    public User confirmLoginOtp(User pending) {
        return users.findById(pending.id()).filter(AccountAccess::isActive)
                .filter(user -> java.util.Objects.equals(user.authVersion(), pending.authVersion())
                        && java.util.Objects.equals(user.passwordHash(), pending.passwordHash()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "กรุณาเริ่มเข้าสู่ระบบใหม่"));
    }

    public User revokeOtherSessions(User user) {
        return modify(byId(user).addCriteria(Criteria.where("authVersion").is(user.authVersion())),
                new Update().set("authVersion", UUID.randomUUID().toString()));
    }

    public static String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private User modify(Query query, Update update) {
        User changed = mongo.findAndModify(query, update.set("updatedAt", Instant.now()),
                FindAndModifyOptions.options().returnNew(true), User.class);
        if (changed == null) throw new ResponseStatusException(HttpStatus.CONFLICT, "ข้อมูลบัญชีเปลี่ยนแปลง กรุณาลองอีกครั้ง");
        return changed;
    }

    private Query byId(User user) {
        return Query.query(Criteria.where("id").is(user.id()));
    }

    private void saveConsent(String userId, String type, boolean accepted) {
        consents.save(new ConsentRecord(userId + ":" + type, userId, type, "2.4", accepted, Instant.now()));
    }

    private boolean consent(String userId, String type) {
        return consents.findById(userId + ":" + type).map(ConsentRecord::accepted).orElse(false);
    }

    private synchronized void ensureEmailIndex() {
        if (emailIndexReady) return;
        mongo.indexOps(User.class).ensureIndex(new Index().on("email", ASC).unique().sparse().named("unique_user_email"));
        emailIndexReady = true;
    }

    private String normalizePhone(String phone) {
        String normalized = phone.replaceAll("[() .-]", "");
        if (!normalized.matches("\\+?[0-9]{8,15}")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "กรุณาตรวจสอบเบอร์โทรศัพท์");
        }
        return normalized;
    }

    private ResponseStatusException emailConflict() {
        return new ResponseStatusException(HttpStatus.CONFLICT, "อีเมลนี้ถูกใช้งานแล้ว");
    }
}
