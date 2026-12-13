package com.example.project.portal;

import com.example.project.account.model.User;
import com.example.project.account.service.AccountAccess;
import com.example.project.account.service.AccountService;
import com.example.project.admin.audit.model.AuditLog;
import com.example.project.admin.moderation.model.DisputeCase;
import com.example.project.admin.moderation.model.ReviewReport;
import com.example.project.admin.platform.model.Announcement;
import com.example.project.admin.platform.model.PlatformSetting;
import com.example.project.admin.staff.model.StaffPermission;
import com.example.project.admin.support.model.PetIncident;
import com.example.project.admin.support.model.SupportTicket;
import com.example.project.admin.verification.model.ShopVerification;
import com.example.project.booking.Booking;
import com.example.project.payment.model.Payment;
import com.example.project.payment.model.PaymentStatus;
import com.example.project.admin.payout.model.ShopPayout;
import com.example.project.portal.PortalService.*;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.*;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/admin/portal")
public class AdminPortalController {
    private final AccountAccess access;
    private final AccountService accounts;
    private final PortalService portal;
    private final MongoTemplate mongo;
    private final com.example.project.admin.policy.service.FeePolicyService feePolicies;

    public AdminPortalController(AccountAccess access, AccountService accounts, PortalService portal, MongoTemplate mongo,
                                 com.example.project.admin.policy.service.FeePolicyService feePolicies) {
        this.access = access;
        this.accounts = accounts;
        this.portal = portal;
        this.mongo = mongo;
        this.feePolicies = feePolicies;
    }

    public record WithNote(@NotBlank @Size(max=50) String action, @Size(max=4000) String note, @PositiveOrZero BigDecimal amount) {}
    public record Publish(@NotBlank @Size(max=160) String title, @NotBlank @Size(max=5000) String content,
            @Pattern(regexp="all|customer|shop") @NotBlank String audience, Instant scheduledAt) {}
    public record Setting(@Pattern(regexp="commissionPercent|depositPercent|cancelHours|minPayout|shopVerificationRequired|maintenance") @NotBlank String key,
            @NotBlank @Size(max=40) String value, java.time.LocalDate effectiveDate) {}
    public record StaffInput(@NotBlank @Size(max=120) String name, @NotBlank @Email @Size(max=254) String email,
            @NotBlank @Pattern(regexp="[+0-9() .-]{8,24}") String phone, @NotBlank @Size(min=12,max=128) String password,
            boolean active, @NotNull List<String> permissions) {}
    public record Grants(boolean active, @NotNull List<String> permissions) {}
    private static final Set<String> PERMISSIONS = Set.of("tickets", "faq");

    @GetMapping("/overview")
    Map<String, Object> overview(HttpServletRequest request) {
        access.requireAdmin(request);
        return Map.of("accounts", mongo.estimatedCount(User.class), "bookings", mongo.estimatedCount(Booking.class),
                "pendingShops", count("status", "PENDING", ShopVerification.class), "disputes", count("status", "OPEN", DisputeCase.class),
                "incidents", count("status", "OPEN", PetIncident.class), "tickets", mongo.estimatedCount(SupportTicket.class),
                "pendingPayments", count("status", PaymentStatus.PENDING_REVIEW, Payment.class),
                "logs", portal.recent(AuditLog.class, "createdAt").stream().limit(5).toList());
    }

    private long count(String field, Object value, Class<?> type) {
        return mongo.count(Query.query(Criteria.where(field).is(value)), type);
    }

    @GetMapping("/transactions")
    List<BookingRow> transactions(@RequestParam(defaultValue="") String q, HttpServletRequest request) {
        access.requireAdmin(request);
        if (q.isBlank()) return portal.recent(Booking.class, "createdAt").stream().map(portal::bookingRow).toList();
        Payment payment = mongo.findById(q.trim(), Payment.class);
        Booking booking = mongo.findById(payment == null ? q.trim() : payment.getBookingId(), Booking.class);
        return booking == null ? List.of() : List.of(portal.bookingRow(booking));
    }

    @GetMapping("/payouts")
    List<ShopPayout> payouts(HttpServletRequest request) {
        access.requireAdmin(request);
        return portal.recent(ShopPayout.class, "createdAt");
    }

    @GetMapping("/verifications")
    List<Map<String, Object>> verifications(HttpServletRequest request) {
        access.requireAdmin(request);
        return portal.recent(ShopVerification.class, "submittedAt").stream().map(row -> {
            ShopProfile shop = mongo.findById(row.shopId(), ShopProfile.class);
            return Map.<String, Object>of("verification", row, "name", shop == null ? row.shopId() : shop.name(),
                    "documents", portal.filenames(row.documentUrls()));
        }).toList();
    }

    @GetMapping("/verifications/{id}/documents/{file}")
    ResponseEntity<byte[]> verificationEvidence(@PathVariable String id, @PathVariable String file, HttpServletRequest request) {
        access.requireAdmin(request);
        if (!portal.require(id, ShopVerification.class).documentUrls().contains(file)) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        return PortalController.download(portal.require(file, Evidence.class));
    }

    @PatchMapping("/verifications/{id}")
    void reviewShop(@PathVariable String id, @Valid @RequestBody WithNote input, HttpServletRequest request) {
        User actor = access.requireAdmin(request);
        if (!Set.of("APPROVED", "CHANGES_REQUESTED", "REJECTED").contains(input.action())) bad();
        String note = note(input, !input.action().equals("APPROVED"));
        change(Query.query(Criteria.where("id").is(id).and("status").is("PENDING")), new Update()
                .set("status", input.action()).set("rejectionReason", note).set("reviewedAt", Instant.now())
                .set("reviewedBy", actor.id()), ShopVerification.class);
        if (input.action().equals("APPROVED")) {
            mongo.updateFirst(Query.query(Criteria.where("id").is(id)),
                    new Update().set("status", com.example.project.shop.Shop.Status.OPEN), com.example.project.shop.Shop.class);
        }
        portal.recordVerificationEvent(id, input.action(), note);
        portal.audit(actor, input.action(), "SHOP_VERIFICATION", id);
    }

    @PatchMapping("/disputes/{id}")
    void decide(@PathVariable String id, @Valid @RequestBody WithNote input, HttpServletRequest request) {
        User actor = access.requireAdmin(request);
        if (!Set.of("REFUND", "PARTIAL_REFUND", "REJECT").contains(input.action())) bad();
        String reason = note(input, true);
        if (input.action().equals("REJECT") && input.amount() != null && input.amount().signum() != 0) bad();
        DisputeCase dispute = portal.require(id, DisputeCase.class);
        BigDecimal amount = input.amount() == null ? BigDecimal.ZERO : input.amount();
        if (!input.action().equals("REJECT")) {
            BigDecimal paid = portal.bookingRow(portal.require(dispute.bookingId(), Booking.class)).payments().stream()
                    .filter(p -> PaymentStatus.CONFIRMED == p.status()).map(PaymentRow::amount).reduce(BigDecimal.ZERO, BigDecimal::add);
            if (amount.signum() == 0 || amount.compareTo(paid) > 0) bad();
        }
        change(Query.query(Criteria.where("id").is(id).and("status").is("OPEN")), new Update()
                .set("status", "RESOLVED").set("decision", input.action() + ": " + reason).set("refundAmount", amount)
                .set("handledBy", actor.id()).set("resolvedAt", Instant.now()), DisputeCase.class);
        portal.audit(actor, input.action(), "DISPUTE", id);
    }

    @GetMapping("/incidents")
    List<Map<String, Object>> incidents(HttpServletRequest request) {
        access.requireAdmin(request);
        return portal.recent(PetIncident.class, "id").stream().map(incident -> {
            var notes = mongo.find(Query.query(Criteria.where("incidentId").is(incident.id()))
                    .with(org.springframework.data.domain.Sort.by("createdAt")), IncidentNote.class);
            return Map.<String, Object>of("incident", incident, "notes", notes);
        }).toList();
    }

    @org.springframework.data.mongodb.core.mapping.Document("pet_incident_notes")
    public record IncidentNote(@org.springframework.data.annotation.Id String id, String incidentId, String actorId, String note, Instant createdAt) {}

    @PatchMapping("/incidents/{id}")
    void incident(@PathVariable String id, @Valid @RequestBody WithNote input, HttpServletRequest request) {
        User actor = access.requireAdmin(request);
        if (!Set.of("NOTE", "CLOSE").contains(input.action())) bad();
        String details = note(input, true);
        Update update = new Update().set("assignedTo", actor.id()).set("updatedAt", Instant.now());
        if (input.action().equals("CLOSE")) update.set("status", "CLOSED").set("resolvedAt", Instant.now());
        change(Query.query(Criteria.where("id").is(id).and("status").ne("CLOSED")), update, PetIncident.class);
        mongo.insert(new IncidentNote(null, id, actor.id(), details, Instant.now()));
        portal.audit(actor, input.action(), "PET_INCIDENT", id);
    }

    record ReportRow(ReviewReport report, Review review) {}

    @GetMapping("/reviews")
    List<ReportRow> reviews(HttpServletRequest request) {
        access.requireAdmin(request);
        return portal.recent(ReviewReport.class, "id").stream()
                .map(report -> new ReportRow(report, mongo.findById(report.reviewId(), Review.class))).toList();
    }

    @PatchMapping("/reviews/{id}")
    void review(@PathVariable String id, @Valid @RequestBody WithNote input, HttpServletRequest request) {
        User actor = access.requireAdmin(request);
        if (!Set.of("KEEP", "HIDE", "REMOVE").contains(input.action())) bad();
        ReviewReport report = portal.require(id, ReviewReport.class);
        change(Query.query(Criteria.where("id").is(id).and("status").ne("RESOLVED")), new Update()
                .set("status", "RESOLVED").set("decision", input.action()).set("reviewedBy", actor.id())
                .set("reviewedAt", Instant.now()), ReviewReport.class);
        if (!input.action().equals("KEEP")) {
            mongo.updateFirst(Query.query(Criteria.where("_id").is(report.reviewId())),
                    new Update().set("status", input.action().equals("REMOVE") ? "REMOVED" : "HIDDEN"), Review.class);
        }
        portal.audit(actor, input.action(), "REVIEW_REPORT", id);
    }

    @GetMapping("/announcements")
    List<Announcement> announcements(HttpServletRequest request) {
        access.requireAdmin(request);
        return portal.recent(Announcement.class, "publishedAt");
    }

    @PostMapping("/announcements")
    Announcement publish(@Valid @RequestBody Publish input, HttpServletRequest request) {
        User actor = access.requireAdmin(request);
        var row = mongo.insert(new Announcement(null, input.title().trim(), input.content().trim(),
                List.of(input.audience()), "PUBLISHED", input.scheduledAt() == null ? Instant.now() : input.scheduledAt(), actor.id()));
        portal.audit(actor, "PUBLISH", "ANNOUNCEMENT", row.id());
        return row;
    }

    @GetMapping("/settings")
    List<PlatformSetting> settings(HttpServletRequest request) {
        access.requireAdmin(request);
        List<PlatformSetting> values = new ArrayList<>(portal.recent(PlatformSetting.class, "settingKey").stream()
                .filter(item -> !item.settingKey().equals("commissionPercent")).toList());
        feePolicies.list().stream().filter(policy -> policy.state() == com.example.project.admin.policy.model.PolicyState.ACTIVE)
                .findFirst().ifPresent(policy -> values.add(new PlatformSetting("commissionPercent", "commissionPercent",
                        policy.feeRate().toPlainString(), "NUMBER", policy.effectiveDate()
                                .atStartOfDay(java.time.ZoneId.of("Asia/Bangkok")).toInstant(), policy.updatedBy(), policy.updatedAt())));
        return values;
    }

    @PutMapping("/settings")
    PlatformSetting setting(@Valid @RequestBody Setting input, HttpServletRequest request) {
        User actor = access.requireAdmin(request);
        if (input.key().equals("commissionPercent")) return saveCommission(actor, input);
        boolean flag = Set.of("shopVerificationRequired", "maintenance").contains(input.key());
        try {
            if (flag) {
                if (!Set.of("true", "false").contains(input.value())) bad();
            } else {
                BigDecimal decimal = new BigDecimal(input.value());
                if (decimal.signum() < 0 || (input.key().endsWith("Percent") && decimal.compareTo(BigDecimal.valueOf(100)) > 0)) bad();
            }
        } catch (NumberFormatException e) { bad(); }
        Instant now = Instant.now();
        PlatformSetting row = mongo.save(new PlatformSetting(input.key(), input.key(), input.value(),
                flag ? "BOOLEAN" : "NUMBER", now, actor.id(), now));
        portal.audit(actor, "UPDATE", "PLATFORM_SETTING", row.id());
        return row;
    }

    private PlatformSetting saveCommission(User actor, Setting input) {
        BigDecimal rate;
        try {
            rate = new BigDecimal(input.value());
        } catch (NumberFormatException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "กรุณาระบุค่าธรรมเนียมเป็นตัวเลข");
        }
        if (rate.scale() > 2 || rate.signum() < 0 || rate.compareTo(BigDecimal.valueOf(30)) > 0 || input.effectiveDate() == null) bad();
        var policy = feePolicies.create(new com.example.project.admin.policy.dto.FeePolicyDtos.CreateFeePolicyRequest(
                rate, input.effectiveDate(), null), actor.id());
        portal.audit(actor, "UPDATE", "FEE_POLICY", policy.feePolicyId());
        return new PlatformSetting("commissionPercent", "commissionPercent", policy.feeRate().toPlainString(), "NUMBER",
                policy.effectiveDate().atStartOfDay(java.time.ZoneId.of("Asia/Bangkok")).toInstant(), actor.id(), policy.updatedAt());
    }

    @GetMapping("/closures")
    List<Closure> closures(HttpServletRequest request) {
        access.requireAdmin(request);
        return portal.recent(Closure.class, "requestedAt");
    }

    @PatchMapping("/closures/{id}")
    void closure(@PathVariable String id, @Valid @RequestBody WithNote input, HttpServletRequest request) {
        User actor = access.requireAdmin(request);
        if (!Set.of("APPROVE", "REJECT").contains(input.action())) bad();
        User account = portal.require(id, User.class);
        if (Set.of("admin", "staff").contains(AccountAccess.role(account))) bad();
        Query pending = Query.query(Criteria.where("id").is(id).and("status").is("PENDING"));
        if (!mongo.exists(pending, Closure.class)) throw new ResponseStatusException(HttpStatus.CONFLICT);
        boolean approve = input.action().equals("APPROVE");
        if (approve && portal.closure(account).values().stream().anyMatch(v -> v instanceof Long n && n > 0)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "บัญชียังมีรายการค้างดำเนินการ");
        }
        change(pending, new Update().set("status", approve ? "APPROVED" : "REJECTED")
                .set("reviewedAt", Instant.now()).set("reviewedBy", actor.id()), Closure.class);
        if (approve) {
            mongo.updateFirst(Query.query(Criteria.where("id").is(id)), new Update().set("status", "CLOSED")
                    .set("authVersion", UUID.randomUUID().toString()).set("updatedAt", Instant.now()), User.class);
            mongo.updateFirst(Query.query(Criteria.where("id").is(id)),
                    new Update().set("status", com.example.project.shop.Shop.Status.CLOSED), com.example.project.shop.Shop.class);
        }
        portal.audit(actor, input.action(), "ACCOUNT_CLOSURE", id);
    }

    @GetMapping("/audit")
    List<AuditLog> audit(HttpServletRequest request) {
        access.requireAdmin(request);
        return portal.recent(AuditLog.class, "createdAt");
    }

    public record StaffRow(String id, String name, String email, String status, List<String> permissions) {}

    @GetMapping("/staff")
    List<StaffRow> staff(HttpServletRequest request) {
        access.requireAdmin(request);
        return mongo.find(Query.query(Criteria.where("roles").is("SUPPORT_STAFF")), User.class).stream().map(this::staffRow).toList();
    }

    @PostMapping("/staff")
    StaffRow createStaff(@Valid @RequestBody StaffInput input, HttpServletRequest request) {
        User actor = access.requireAdmin(request);
        validateGrants(input.permissions());
        User staff = accounts.createSupportStaff(input.name(), input.email(), input.phone(), input.password(), input.active());
        mongo.save(new StaffPermission(staff.id(), staff.id(), input.permissions().stream().distinct().toList(), actor.id(), Instant.now()));
        portal.audit(actor, "CREATE", "STAFF", staff.id());
        return staffRow(staff);
    }

    @PutMapping("/staff/{id}")
    StaffRow grants(@PathVariable String id, @Valid @RequestBody Grants input, HttpServletRequest request) {
        User actor = access.requireAdmin(request);
        validateGrants(input.permissions());
        User staff = accounts.setStaffActive(id, input.active());
        mongo.save(new StaffPermission(id, id, input.permissions().stream().distinct().toList(), actor.id(), Instant.now()));
        portal.audit(actor, "UPDATE", "STAFF", id);
        return staffRow(staff);
    }

    private StaffRow staffRow(User user) {
        StaffPermission grant = mongo.findById(user.id(), StaffPermission.class);
        return new StaffRow(user.id(), user.fullName(), user.email(), user.status(), grant == null ? List.of() : grant.permissions());
    }

    private void validateGrants(List<String> grants) {
        if (!PERMISSIONS.containsAll(grants)) bad();
    }

    private void change(Query query, Update update, Class<?> type) {
        if (mongo.updateFirst(query, update, type).getMatchedCount() != 1) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "รายการไม่มีอยู่หรือสถานะเปลี่ยนแล้ว");
        }
    }

    private String note(WithNote input, boolean required) {
        String value = input.note() == null ? "" : input.note().trim();
        if (required && value.isEmpty()) bad();
        return value;
    }

    private void bad() { throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "กรุณาตรวจสอบข้อมูล"); }
}
