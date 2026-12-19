package com.example.project.portal;

import com.example.project.account.service.AccountAccess;
import com.example.project.admin.platform.model.Announcement;
import com.example.project.portal.PortalService.*;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.*;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.*;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/account")
public class PortalController {
    private final AccountAccess access;
    private final PortalService portal;
    private final MongoTemplate mongo;

    public PortalController(AccountAccess access, PortalService portal, MongoTemplate mongo) {
        this.access = access;
        this.portal = portal;
        this.mongo = mongo;
    }

    @GetMapping("/me/history")
    List<BookingRow> history(HttpServletRequest request) { return portal.history(access.requireUser(request)); }

    @GetMapping("/me/pets")
    List<Pet> pets(HttpServletRequest request) { return portal.pets(access.requireUser(request)); }

    @PostMapping("/me/pets")
    Pet pet(@Valid @RequestBody PetInput input, HttpServletRequest request) {
        return portal.savePet(access.requireUser(request), null, input);
    }

    @PutMapping("/me/pets/{id}")
    Pet updatePet(@PathVariable String id, @Valid @RequestBody PetInput input, HttpServletRequest request) {
        return portal.savePet(access.requireUser(request), id, input);
    }

    @GetMapping("/me/closure")
    Map<String, Object> closure(HttpServletRequest request) { return portal.closure(access.requireUser(request)); }

    @PostMapping("/me/closure")
    Map<String, Object> close(HttpServletRequest request) { return portal.requestClosure(access.requireUser(request)); }

    public record ShopTransfer(String id, Instant createdAt, BigDecimal netAmount, String status) {}

    @GetMapping("/me/shop-payouts")
    List<ShopTransfer> shopPayouts(HttpServletRequest request) {
        var user = access.requireUser(request);
        PortalService.role(user, "shop");
        Query query = Query.query(Criteria.where("shopId").is(user.id())).with(org.springframework.data.domain.Sort.by(
                org.springframework.data.domain.Sort.Direction.DESC, "createdAt")).limit(200);
        return mongo.find(query, com.example.project.admin.payout.model.ShopPayout.class).stream()
                .map(row -> new ShopTransfer(row.getPayoutId(), row.getCreatedAt(), row.getNetAmount(), row.getStatus().name()))
                .toList();
    }

    @GetMapping("/me/shop")
    ResponseEntity<ShopEditor> shop(HttpServletRequest request) {
        ShopEditor profile = portal.shopProfile(access.requireUser(request));
        return profile == null ? ResponseEntity.noContent().build() : ResponseEntity.ok(profile);
    }

    @PutMapping("/me/shop")
    ShopEditor shop(@Valid @RequestBody ShopEditor input, HttpServletRequest request) {
        return portal.saveShopProfile(access.requireUser(request), input);
    }

    @GetMapping("/me/verification")
    Map<String, Object> verification(HttpServletRequest request) {
        var row = portal.verification(access.requireUser(request));
        return row == null ? Map.of() : Map.of("verification", row, "documents", portal.filenames(row.documentUrls()),
                "history", portal.verificationHistory(row.shopId()));
    }

    @PostMapping("/me/verification")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void verify(@RequestParam String registrationNumber, @RequestParam String signatory,
            @RequestParam List<MultipartFile> files, HttpServletRequest request) throws IOException {
        portal.verify(access.requireUser(request), registrationNumber, signatory, files);
    }

    @GetMapping("/disputes")
    List<Map<String, Object>> cases(HttpServletRequest request) { return portal.cases(access.requireUser(request)); }

    @PostMapping("/disputes")
    @ResponseStatus(HttpStatus.CREATED)
    void openCase(@RequestParam String bookingId, @RequestParam String category, @RequestParam String subject,
            @RequestParam String description, @RequestParam(defaultValue="") String eventDate,
            @RequestParam(defaultValue="") String outcome, @RequestParam(required=false) BigDecimal amount,
            @RequestParam(required=false) List<MultipartFile> files, HttpServletRequest request) throws IOException {
        portal.openCase(access.requireUser(request), bookingId, category, subject, description, eventDate, outcome, amount, files);
    }

    @PostMapping("/disputes/{id}/response")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void respond(@PathVariable String id, @RequestParam String response,
            @RequestParam(required=false) List<MultipartFile> files, HttpServletRequest request) throws IOException {
        portal.respond(access.requireUser(request), id, response, files);
    }

    @GetMapping("/disputes/{id}/documents/{file}")
    ResponseEntity<byte[]> caseEvidence(@PathVariable String id, @PathVariable String file, HttpServletRequest request) {
        return download(portal.caseEvidence(access.requireUser(request), id, file));
    }

    @GetMapping("/me/staff-permissions")
    List<String> staffPermissions(HttpServletRequest request) {
        var user = access.requireUser(request);
        PortalService.role(user, "staff");
        var row = mongo.findById(user.id(), com.example.project.admin.staff.model.StaffPermission.class);
        return row == null ? List.of() : row.permissions();
    }

    public record ReviewInput(@jakarta.validation.constraints.Min(1) @jakarta.validation.constraints.Max(5) int rating,
            @jakarta.validation.constraints.NotBlank @jakarta.validation.constraints.Size(max=2000) String content) {}
    public record ReportInput(@jakarta.validation.constraints.NotBlank @jakarta.validation.constraints.Size(max=1000) String reason) {}

    @GetMapping("/reviews")
    List<Review> reviews(HttpServletRequest request) { return portal.reviews(access.requireUser(request)); }

    @PostMapping("/reviews/{bookingId}")
    @ResponseStatus(HttpStatus.CREATED)
    Review review(@PathVariable String bookingId, @Valid @RequestBody ReviewInput input, HttpServletRequest request) {
        return portal.createReview(access.requireUser(request), bookingId, input.rating(), input.content());
    }

    @PostMapping("/reviews/{id}/report")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void report(@PathVariable String id, @Valid @RequestBody ReportInput input, HttpServletRequest request) {
        portal.reportReview(access.requireUser(request), id, input.reason());
    }

    @GetMapping("/platform-status")
    Map<String, Boolean> platformStatus() {
        var setting = mongo.findById("maintenance", com.example.project.admin.platform.model.PlatformSetting.class);
        return Map.of("maintenance", setting != null && Boolean.parseBoolean(setting.settingValue()));
    }

    @GetMapping("/announcements")
    List<Announcement> announcements(HttpServletRequest request) {
        String role = AccountAccess.role(access.requireUser(request));
        return mongo.find(Query.query(Criteria.where("status").is("PUBLISHED").and("publishedAt").lte(Instant.now())
                .and("targetRoles").in("all", role)).with(org.springframework.data.domain.Sort.by(
                        org.springframework.data.domain.Sort.Direction.DESC, "publishedAt")).limit(30), Announcement.class);
    }

    static ResponseEntity<byte[]> download(Evidence file) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .header("X-Content-Type-Options", "nosniff")
                .headers(headers -> headers.setContentDisposition(ContentDisposition.attachment().filename(file.name(), StandardCharsets.UTF_8).build()))
                .contentType(MediaType.parseMediaType(file.type())).body(file.bytes());
    }
}
