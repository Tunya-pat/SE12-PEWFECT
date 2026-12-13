package com.example.project.portal;

import com.example.project.account.model.User;
import com.example.project.account.service.AccountAccess;
import com.example.project.admin.audit.model.AuditLog;
import com.example.project.admin.moderation.model.DisputeCase;
import com.example.project.admin.support.model.PetIncident;
import com.example.project.admin.verification.model.ShopVerification;
import com.example.project.booking.Booking;
import com.example.project.booking.BookingRepository;
import com.example.project.booking.BookingStatus;
import com.example.project.payment.model.Payment;
import com.example.project.payment.repository.PaymentRepository;
import com.example.project.payment.model.PaymentStatus;
import com.example.project.shop.Shop;
import com.example.project.shop.ShopService;
import jakarta.validation.constraints.*;
import java.io.IOException;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;
import org.bson.Document;
import org.springframework.data.annotation.Id;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@Service
public class PortalService {
    private final MongoTemplate mongo;
    private final BookingRepository bookings;
    private final PaymentRepository payments;
    private final ShopService shops;

    public PortalService(MongoTemplate mongo, BookingRepository bookings, PaymentRepository payments, ShopService shops) {
        this.mongo = mongo;
        this.bookings = bookings;
        this.payments = payments;
        this.shops = shops;
    }

    @org.springframework.data.mongodb.core.mapping.Document("account_shop_profiles")
    public record ShopProfile(@Id String id, String name, String description, String address,
            String mapLink, List<String> services, Photo photo) {}
    public record ShopEditor(String id, @NotBlank @Size(max=120) String name,
            @Size(max=1500) String description, @NotBlank @Size(max=400) String address,
            @Pattern(regexp="(?:https://[^\\s]+)?") @Size(max=500) String mapLink,
            @Size(max=20) List<@NotBlank @Size(max=120) String> services, @jakarta.validation.Valid Photo photo,
            @Size(max=40) String phone, @Size(max=120) String openingHours, Shop.Status status,
            @Size(max=500) String imageUrl) {}
    public record Photo(@NotBlank @Size(max=255) String name,
            @NotBlank @Pattern(regexp="data:image/(png|jpeg);base64,[A-Za-z0-9+/=]+") @Size(max=2800000) String url) {}
    public record BookingRow(String id, String shopId, String shop, String customer, String pet,
            Instant date, BigDecimal amount, String status, List<PaymentRow> payments) {}
    public record PaymentRow(String id, BigDecimal amount, PaymentStatus status, Instant createdAt) {}
    public record PetInput(@NotBlank @Size(max=120) String name, @NotBlank @Size(max=80) String species) {}
    @org.springframework.data.mongodb.core.mapping.Document("pets")
    public record Pet(@Id String id, String name, String species, String ownerId) {}
    @org.springframework.data.mongodb.core.mapping.Document("account_closure_requests")
    public record Closure(@Id String id, String status, Instant requestedAt, Instant reviewedAt, String reviewedBy) {}
    @org.springframework.data.mongodb.core.mapping.Document("reviews")
    public record Review(@Id String id, String customerId, String shopId, int rating, String content, String status, Instant createdAt) {}
    @org.springframework.data.mongodb.core.mapping.Document("portal_documents")
    public record Evidence(@Id String id, String name, String type, byte[] bytes) {}
    @org.springframework.data.mongodb.core.mapping.Document("dispute_details")
    public record CaseDetails(@Id String id, String category, String subject, String eventDate, String requestedOutcome,
            BigDecimal requestedAmount, String shopResponse, List<String> shopEvidence) {}

    public <T> List<T> recent(Class<T> type, String field) {
        return mongo.find(new Query().with(Sort.by(Sort.Direction.DESC, field)).limit(200), type);
    }

    public <T> T require(String id, Class<T> type) {
        T result = mongo.findById(id, type);
        if (result == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        return result;
    }

    public void audit(User actor, String action, String type, String id) {
        mongo.insert(new AuditLog(null, actor.id(), action, type, id, new Document("actorName", actor.fullName()), Instant.now()));
    }

    public static void role(User user, String expected) {
        if (!AccountAccess.role(user).equals(expected)) throw new ResponseStatusException(HttpStatus.FORBIDDEN);
    }

    public ShopEditor shopProfile(User user) {
        role(user, "shop");
        return shopEditor(shops.findOwnedShop(user.id()).orElse(null), mongo.findById(user.id(), ShopProfile.class));
    }

    public ShopEditor saveShopProfile(User user, ShopEditor p) {
        role(user, "shop");
        var existing = shops.findOwnedShop(user.id());
        Shop shop = existing.orElseGet(Shop::new);
        ShopProfile profile = new ShopProfile(user.id(), p.name().trim(),
                p.description() == null ? "" : p.description().trim(), p.address().trim(), p.mapLink(),
                p.services() == null ? List.of() : p.services(), p.photo());
        shop.setOwnerId(user.id());
        shop.setName(profile.name());
        shop.setDescription(profile.description());
        shop.setAddress(profile.address());
        if (p.phone() != null) shop.setPhone(p.phone().trim());
        if (p.openingHours() != null) shop.setOpeningHours(p.openingHours().trim());
        if (p.imageUrl() != null) shop.setImageUrl(p.imageUrl().trim());
        if (existing.isPresent() && p.status() != null) shop.setStatus(p.status());
        if (shop.getCreatedAt() == null) shop.setCreatedAt(Instant.now());
        Shop saved = existing.isPresent() ? shops.replaceExisting(shop) : shops.create(user, shop);
        return shopEditor(saved, mongo.save(profile));
    }

    private ShopEditor shopEditor(Shop shop, ShopProfile profile) {
        if (shop == null && profile == null) return null;
        String mapLink = profile == null ? "" : profile.mapLink();
        List<String> services = profile == null || profile.services() == null ? List.of() : profile.services();
        Photo photo = profile == null ? null : profile.photo();
        if (shop == null) {
            return new ShopEditor(null, profile.name(), profile.description(), profile.address(), mapLink,
                    services, photo, null, null, null, null);
        }
        return new ShopEditor(shop.getId(), shop.getName(), shop.getDescription(), shop.getAddress(), mapLink,
                services, photo, shop.getPhone(), shop.getOpeningHours(), shop.getStatus(), shop.getImageUrl());
    }

    public List<Pet> pets(User user) {
        role(user, "customer");
        return mongo.find(Query.query(Criteria.where("ownerId").is(user.id())), Pet.class);
    }

    public Pet savePet(User user, String id, PetInput input) {
        role(user, "customer");
        if (id != null && !user.id().equals(require(id, Pet.class).ownerId())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        return mongo.save(new Pet(id, input.name().trim(), input.species().trim(), user.id()));
    }

    private List<Booking> ownBookings(User user) {
        return AccountAccess.role(user).equals("shop") ? bookings.findByShopId(user.id())
                : bookings.findByUserIdOrderByCreatedAtDesc(user.id());
    }

    public List<BookingRow> history(User user) {
        return ownBookings(user).stream().map(this::bookingRow).toList();
    }

    public BookingRow bookingRow(Booking b) {
        Shop shop = b.shopId == null ? null : mongo.findById(b.shopId, Shop.class);
        User customer = b.userId == null ? null : mongo.findById(b.userId, User.class);
        Pet pet = b.getPetId() == null ? null : mongo.findById(b.getPetId(), Pet.class);
        return new BookingRow(b.id, b.shopId, shop == null ? b.shopId : shop.getName(),
                customer == null ? b.userId : customer.fullName(), pet == null ? b.getPetId() : pet.name(),
                b.getBookedFor(), b.totalPrice, b.status.name(),
                payments.findByBookingIdOrderByCreatedAtAsc(b.id).stream()
                    .map(p -> new PaymentRow(p.getPaymentId(), p.getAmount(), p.getStatus(), p.getCreatedAt())).toList());
    }

    public Map<String, Object> closure(User user) {
        long openBookings = ownBookings(user).stream().filter(b -> !Set.of(
                BookingStatus.COMPLETED.name(), BookingStatus.CANCELLED.name(), "REJECTED").contains(b.status.name())).count();
        String party = AccountAccess.role(user).equals("shop") ? "shopId" : "reporterId";
        long openCases = mongo.count(Query.query(Criteria.where(party).is(user.id()).and("status").ne("RESOLVED")), DisputeCase.class);
        String paymentParty = AccountAccess.role(user).equals("shop") ? "shopId" : "customerId";
        long openPayments = mongo.count(Query.query(Criteria.where(paymentParty).is(user.id()).and("status")
                .in(PaymentStatus.PENDING, PaymentStatus.PENDING_REVIEW)), Payment.class);
        Closure existing = mongo.findById(user.id(), Closure.class);
        return Map.of("openBookings", openBookings, "openCases", openCases, "openPayments", openPayments,
                "status", existing == null ? "NONE" : existing.status());
    }

    public Map<String, Object> requestClosure(User user) {
        if (AccountAccess.role(user).equals("admin") || closure(user).values().stream().anyMatch(v -> v instanceof Long n && n > 0)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "บัญชียังมีรายการที่ต้องดำเนินการ");
        }
        Closure previous = mongo.findById(user.id(), Closure.class);
        if (previous == null) {
            mongo.upsert(Query.query(Criteria.where("id").is(user.id())), new Update()
                    .setOnInsert("status", "PENDING").setOnInsert("requestedAt", Instant.now()), Closure.class);
        } else if ("REJECTED".equals(previous.status())) {
            mongo.updateFirst(Query.query(Criteria.where("id").is(user.id()).and("status").is("REJECTED")), new Update()
                    .set("status", "PENDING").set("requestedAt", Instant.now()).unset("reviewedAt").unset("reviewedBy"), Closure.class);
        }
        return closure(user);
    }

    public List<String> saveEvidence(List<MultipartFile> files, int maximum) throws IOException {
        if (files == null || files.isEmpty()) return List.of();
        if (files.size() > maximum) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "จำนวนไฟล์เกินกำหนด");
        List<Evidence> documents = new ArrayList<>();
        for (MultipartFile f : files) {
            if (f.isEmpty() || f.getSize() > 5 * 1024 * 1024) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "ไฟล์ต้องมีขนาดไม่เกิน 5 MB");
            byte[] bytes = f.getBytes();
            String type = detectType(bytes);
            String name = Objects.requireNonNullElse(f.getOriginalFilename(), "document").replaceAll("[\\p{Cntrl}/\\\\]", "_");
            documents.add(new Evidence(UUID.randomUUID().toString(), name.substring(0, Math.min(200, name.length())), type, bytes));
        }
        mongo.insertAll(documents);
        return documents.stream().map(Evidence::id).toList();
    }

    private String detectType(byte[] b) {
        if (b.length >= 5 && b[0]=='%' && b[1]=='P' && b[2]=='D' && b[3]=='F' && b[4]=='-') return "application/pdf";
        if (b.length >= 8 && (b[0]&255)==137 && b[1]=='P' && b[2]=='N' && b[3]=='G' && b[4]==13 && b[5]==10 && b[6]==26 && b[7]==10) return "image/png";
        if (b.length >= 3 && (b[0]&255)==255 && (b[1]&255)==216 && (b[2]&255)==255) return "image/jpeg";
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "รองรับ PDF, JPG และ PNG");
    }

    public List<Map<String, String>> filenames(List<String> ids) {
        if (ids == null || ids.isEmpty()) return List.of();
        Query query = Query.query(Criteria.where("id").in(ids));
        query.fields().exclude("bytes");
        Map<String, String> names = new HashMap<>();
        mongo.find(query, Evidence.class).forEach(file -> names.put(file.id(), file.name()));
        return ids.stream().filter(names::containsKey).map(id -> Map.of("id", id, "name", names.get(id))).toList();
    }

    public ShopVerification verification(User owner) {
        role(owner, "shop");
        return mongo.findById(owner.id(), ShopVerification.class);
    }

    @org.springframework.data.mongodb.core.mapping.Document("shop_verification_events")
    public record VerificationEvent(@Id String id, String shopId, String status, String note, Instant createdAt) {}

    public List<VerificationEvent> verificationHistory(String shopId) {
        return mongo.find(Query.query(Criteria.where("shopId").is(shopId))
                .with(Sort.by(Sort.Direction.DESC, "createdAt")).limit(50), VerificationEvent.class);
    }

    public void recordVerificationEvent(String shopId, String status, String note) {
        mongo.insert(new VerificationEvent(null, shopId, status, note, Instant.now()));
    }

    public ShopVerification verify(User owner, String registrationNumber, String signatory, List<MultipartFile> files) throws IOException {
        ShopVerification old = verification(owner);
        if (old != null && Set.of("PENDING", "APPROVED").contains(old.status())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "คำขอนี้อยู่ระหว่างตรวจหรืออนุมัติแล้ว");
        }
        if (files == null || files.size() != 4) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "ต้องแนบเอกสาร 4 รายการ");
        if (!registrationNumber.matches("[0-9A-Za-z/-]{5,30}") || signatory.isBlank() || signatory.length() > 120) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "กรุณาตรวจสอบเลขทะเบียนและชื่อผู้มีอำนาจ");
        }
        var next = new ShopVerification(owner.id(), owner.id(), saveEvidence(files, 4),
                "PENDING", null, null, Instant.now(), null, registrationNumber, signatory.trim());
        if (old == null) {
            try {
                mongo.insert(next);
            } catch (org.springframework.dao.DuplicateKeyException e) {
                throw new ResponseStatusException(HttpStatus.CONFLICT);
            }
        } else {
            Query query = Query.query(Criteria.where("id").is(owner.id()).and("status").is(old.status()));
            if (mongo.replace(query, next, org.springframework.data.mongodb.core.ReplaceOptions.none()).getModifiedCount() != 1) {
                throw new ResponseStatusException(HttpStatus.CONFLICT);
            }
        }
        recordVerificationEvent(owner.id(), "PENDING", null);
        return next;
    }

    public List<Map<String, Object>> cases(User user) {
        String role = AccountAccess.role(user);
        Query query = new Query().with(Sort.by(Sort.Direction.DESC, "createdAt"));
        if (!role.equals("admin")) query.addCriteria(Criteria.where(role.equals("shop") ? "shopId" : "reporterId").is(user.id()));
        return mongo.find(query.limit(200), DisputeCase.class).stream().map(this::caseView).toList();
    }

    private Map<String, Object> caseView(DisputeCase dispute) {
        Map<String, Object> row = new LinkedHashMap<>();
        CaseDetails details = mongo.findById(dispute.id(), CaseDetails.class);
        row.put("caseData", dispute);
        row.put("details", details);
        row.put("evidence", filenames(dispute.evidenceUrls()));
        row.put("shopEvidence", details == null ? List.of() : filenames(details.shopEvidence()));
        return row;
    }

    public void openCase(User user, String bookingId, String category, String subject, String description,
            String eventDate, String outcome, BigDecimal amount, List<MultipartFile> files) throws IOException {
        role(user, "customer");
        Booking booking = require(bookingId, Booking.class);
        if (!user.id().equals(booking.userId)) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        if (!Set.of("refund", "service", "incident").contains(category) || subject.isBlank() || subject.length() > 160
                || description.isBlank() || description.length() > 5000 || eventDate.length() > 10 || outcome.length() > 150
                || (amount != null && (amount.signum() < 0 || amount.compareTo(booking.totalPrice) > 0))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "กรุณาตรวจสอบรายละเอียดข้อพิพาท");
        }
        String id = UUID.randomUUID().toString();
        List<String> evidence = saveEvidence(files, 5);
        mongo.insert(new CaseDetails(id, category, subject.trim(), eventDate, outcome, amount, null, List.of()));
        mongo.insert(new DisputeCase(id, user.id(), booking.shopId, booking.id, null, description.trim(),
                evidence, "OPEN", null, null, null, Instant.now(), null));
        if (category.equals("incident")) {
            mongo.insert(new PetIncident(id, id, user.id(), subject.trim(), null, description.trim(), "OPEN", null, null));
        }
    }

    public void respond(User user, String id, String response, List<MultipartFile> files) throws IOException {
        role(user, "shop");
        DisputeCase dispute = require(id, DisputeCase.class);
        if (!user.id().equals(dispute.shopId())) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        if (!"OPEN".equals(dispute.status())) throw new ResponseStatusException(HttpStatus.CONFLICT);
        if (response.isBlank() || response.length() > 5000) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        Update update = new Update().set("shopResponse", response.trim());
        if (files != null && !files.isEmpty()) update.set("shopEvidence", saveEvidence(files, 5));
        mongo.updateFirst(Query.query(Criteria.where("id").is(id)), update, CaseDetails.class);
    }

    public List<Review> reviews(User user) {
        String party = AccountAccess.role(user).equals("shop") ? "shopId" : "customerId";
        return mongo.find(Query.query(Criteria.where(party).is(user.id()))
                .with(Sort.by(Sort.Direction.DESC, "createdAt")).limit(200), Review.class);
    }

    public Review createReview(User user, String bookingId, int rating, String content) {
        role(user, "customer");
        Booking booking = require(bookingId, Booking.class);
        if (!user.id().equals(booking.userId)) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        if (booking.status != BookingStatus.COMPLETED) throw new ResponseStatusException(HttpStatus.CONFLICT, "ยังไม่สามารถรีวิวการจองนี้");
        try {
            return mongo.insert(new Review(booking.id, user.id(), booking.shopId, rating, content.trim(), "VISIBLE", Instant.now()));
        } catch (org.springframework.dao.DuplicateKeyException e) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "ส่งรีวิวรายการจองนี้แล้ว");
        }
    }

    public void reportReview(User user, String id, String reason) {
        role(user, "shop");
        Review review = require(id, Review.class);
        if (!user.id().equals(review.shopId()) || !"VISIBLE".equals(review.status())) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        try {
            mongo.insert(new com.example.project.admin.moderation.model.ReviewReport(id, id, user.id(), reason.trim(),
                    "OPEN", null, null, null));
        } catch (org.springframework.dao.DuplicateKeyException e) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "รายงานรีวิวนี้แล้ว");
        }
    }

    public Evidence caseEvidence(User user, String caseId, String evidenceId) {
        DisputeCase dispute = require(caseId, DisputeCase.class);
        String role = AccountAccess.role(user);
        if (!role.equals("admin") && !user.id().equals(dispute.reporterId()) && !user.id().equals(dispute.shopId())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        CaseDetails details = mongo.findById(caseId, CaseDetails.class);
        if ((dispute.evidenceUrls() == null || !dispute.evidenceUrls().contains(evidenceId))
                && (details == null || details.shopEvidence() == null || !details.shopEvidence().contains(evidenceId))) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        return require(evidenceId, Evidence.class);
    }
}
