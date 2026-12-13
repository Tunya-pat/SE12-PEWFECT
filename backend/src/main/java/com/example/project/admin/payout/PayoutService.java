package com.example.project.admin.payout;

import static org.springframework.data.mongodb.core.query.Criteria.where;
import static org.springframework.data.mongodb.core.query.Query.query;

import java.io.InputStream;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.bson.types.ObjectId;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import com.example.project.admin.review.AdminPaymentDtos.PageResponse;
import com.example.project.admin.payout.PayoutDtos.*;
import com.example.project.common.ApiException;
import com.example.project.external.auth.CurrentUser;
import com.example.project.owner.FeePolicyService;
import com.example.project.domain.payment.Payment;
import com.example.project.domain.payment.PaymentStatus;
import com.example.project.domain.payout.PayoutCalculator;
import com.example.project.domain.payout.PayoutItem;
import com.example.project.owner.PayoutScheduleService;
import com.example.project.domain.payout.PayoutStatus;
import com.example.project.domain.policy.PlatformFeePolicy;
import com.example.project.external.auth.Role;
import com.example.project.external.shop.ShopGateway;
import com.example.project.external.shop.ShopInfo;
import com.example.project.domain.payout.ShopPayout;
import com.example.project.domain.payout.ShopPayoutRepository;
import com.example.project.domain.payout.TransferProofStorage;

/**
 * รอบจ่ายเงินให้ร้าน (S5): เตรียมยอด → บันทึกการโอน / แจ้งโอนไม่สำเร็จ → ประวัติ
 *
 * กัน "จ่ายซ้ำ" 2 ชั้น:
 *  1) จองงวดชำระด้วย update แบบมีเงื่อนไข (payoutId ต้องยังว่าง) — สองคนกดเตรียมพร้อมกัน งวดหนึ่งจะไปอยู่ได้ที่เดียว
 *  2) unique index บน items.paymentId ใน shop_payouts
 */
@Service
public class PayoutService {
    private static final Logger log = LoggerFactory.getLogger(PayoutService.class);
    /** ผู้ที่เตรียมยอด / บันทึกการโอน / แจ้งโอนไม่สำเร็จได้ */
    static final Role[] PROCESSORS = {Role.ADMIN, Role.OWNER};
    static final int MAX_REFERENCE = 60;
    static final int MAX_NOTE = 500;
    private static final Pattern REFERENCE = Pattern.compile("[A-Za-z0-9][A-Za-z0-9._/-]*");

    private final MongoTemplate mongo;
    private final ShopPayoutRepository payouts;
    private final ShopGateway shops;
    private final FeePolicyService fees;
    private final PayoutScheduleService schedules;
    private final TransferProofStorage proofs;
    private final Clock clock;

    public PayoutService(MongoTemplate mongo, ShopPayoutRepository payouts, ShopGateway shops, FeePolicyService fees,
                         PayoutScheduleService schedules, TransferProofStorage proofs, Clock clock) {
        this.mongo = mongo;
        this.payouts = payouts;
        this.shops = shops;
        this.fees = fees;
        this.schedules = schedules;
        this.proofs = proofs;
        this.clock = clock;
    }

    private ZoneId zone() { return clock.getZone(); }
    private LocalDate today() { return LocalDate.now(clock); }
    private Instant startOf(LocalDate d) { return d.atStartOfDay(zone()).toInstant(); }

    // ---------- ยอดที่รอเตรียม ----------

    /** งวดที่ยืนยันแล้ว ในช่วงวันที่กำหนด และยังไม่อยู่ใน payout ใด */
    private List<Payment> unpaidConfirmed(LocalDate start, LocalDate end, Set<String> shopIds) {
        Criteria c = where("status").is(PaymentStatus.CONFIRMED)
            .and("confirmedAt").gte(startOf(start)).lt(startOf(end.plusDays(1)))
            .and("payoutId").is(null);
        if (!shopIds.isEmpty()) c = c.and("shopId").in(shopIds);
        return mongo.find(query(c).with(Sort.by(Sort.Direction.ASC, "confirmedAt")), Payment.class);
    }

    private static Map<String, List<Payment>> byShop(List<Payment> list) {
        return list.stream().collect(Collectors.groupingBy(Payment::getShopId, TreeMap::new, Collectors.toList()));
    }

    private static CandidatePayment candidate(Payment p, BigDecimal rate) {
        BigDecimal fee = PayoutCalculator.feeOf(p.getAmount(), rate);
        return new CandidatePayment(p.getPaymentId(), p.getBookingId(), p.getPaymentType(), p.getConfirmedAt(),
            PayoutCalculator.money(p.getAmount()), fee, PayoutCalculator.money(p.getAmount()).subtract(fee));
    }

    private static BigDecimal sum(List<CandidatePayment> list, java.util.function.Function<CandidatePayment, BigDecimal> f) {
        return PayoutCalculator.money(list.stream().map(f).reduce(BigDecimal.ZERO, BigDecimal::add));
    }

    public CandidatesResponse candidates(CurrentUser user, LocalDate start, LocalDate end) {
        user.require(Role.ADMIN, Role.OWNER);
        PayoutCalculator.validatePeriod(start, end, today());
        // อัตราค่าธรรมเนียม = นโยบายที่มีผล ณ วันที่เตรียมยอด (ตรงกับหน้า admin)
        PlatformFeePolicy policy = fees.requireEffectiveAt(today());
        BigDecimal rate = policy.getFeeRate();
        List<ShopCandidate> shopList = new ArrayList<>();
        byShop(unpaidConfirmed(start, end, Set.of())).forEach((shopId, list) -> {
            List<CandidatePayment> rows = list.stream().map(p -> candidate(p, rate)).toList();
            ShopInfo shop = shops.findById(shopId).orElse(null);
            shopList.add(new ShopCandidate(shopId, shop == null ? null : shop.name(), shop != null, rows.size(),
                sum(rows, CandidatePayment::amount), sum(rows, CandidatePayment::feeAmount), sum(rows, CandidatePayment::netAmount), rows));
        });
        BigDecimal gross = PayoutCalculator.money(shopList.stream().map(ShopCandidate::grossAmount).reduce(BigDecimal.ZERO, BigDecimal::add));
        BigDecimal fee = PayoutCalculator.money(shopList.stream().map(ShopCandidate::feeAmount).reduce(BigDecimal.ZERO, BigDecimal::add));
        return new CandidatesResponse(start, end, policy.getFeePolicyId(), rate, gross, fee, gross.subtract(fee), shopList);
    }

    // ---------- เตรียมยอด ----------

    /** จองงวดให้ payout นี้ — สำเร็จเฉพาะงวดที่ยังยืนยันอยู่และยังไม่มีใครจองไป */
    private boolean claim(Payment p, String payoutId) {
        Query q = query(where("_id").is(p.getPaymentId()).and("status").is(PaymentStatus.CONFIRMED).and("payoutId").is(null));
        return mongo.updateFirst(q, new Update().set("payoutId", payoutId).inc("version", 1), Payment.class).getModifiedCount() == 1;
    }

    private void release(String payoutId) {
        mongo.updateMulti(query(where("payoutId").is(payoutId)), new Update().unset("payoutId").inc("version", 1), Payment.class);
    }

    public PrepareResponse prepare(CurrentUser user, PrepareRequest req) {
        user.require(PROCESSORS);
        PayoutCalculator.validatePeriod(req.periodStart(), req.periodEnd(), today());
        Set<String> wanted = req.shopIds() == null ? Set.of()
            : req.shopIds().stream().filter(s -> s != null && !s.isBlank()).map(String::trim).collect(Collectors.toCollection(LinkedHashSet::new));
        PlatformFeePolicy policy = fees.requireEffectiveAt(today());
        String scheduleId = schedules.requireActive().getScheduleId();
        Map<String, List<Payment>> groups = byShop(unpaidConfirmed(req.periodStart(), req.periodEnd(), wanted));

        var threshold = mongo.findById("minPayout", com.example.project.admin.platform.model.PlatformSetting.class);
        BigDecimal minimum = threshold == null ? BigDecimal.ZERO : new BigDecimal(threshold.settingValue());
        List<PayoutDetail> created = new ArrayList<>();
        List<SkippedShop> skipped = new ArrayList<>();
        for (String shopId : wanted) {
            if (!groups.containsKey(shopId)) skipped.add(new SkippedShop(shopId, "ไม่มียอดที่ยืนยันแล้วและยังไม่ได้จ่ายในรอบนี้"));
        }
        groups.forEach((shopId, list) -> {
            ShopInfo shop = shops.findById(shopId).orElse(null);
            if (shop == null || shop.accountNo() == null) {
                skipped.add(new SkippedShop(shopId, "ยังไม่มีข้อมูลบัญชีธนาคารของร้าน"));
                return;
            }
            String payoutId = new ObjectId().toHexString();
            Instant now = Instant.now(clock);
            List<PayoutItem> items = new ArrayList<>();
            for (Payment p : list) {
                if (!claim(p, payoutId)) continue; // ถูกเตรียมไปแล้วโดยอีกคำขอ
                items.add(new PayoutItem(new ObjectId().toHexString(), p.getPaymentId(), p.getBookingId(), p.getPaymentType(),
                    p.getConfirmedAt(), PayoutCalculator.money(p.getAmount()), PayoutCalculator.feeOf(p.getAmount(), policy.getFeeRate())));
            }
            if (items.isEmpty()) {
                skipped.add(new SkippedShop(shopId, "รายการของร้านนี้ถูกเตรียมไปแล้ว"));
                return;
            }
            BigDecimal net = items.stream().map(PayoutItem::getNetAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
            if (net.compareTo(minimum) < 0) {
                release(payoutId);
                skipped.add(new SkippedShop(shopId, "ยอดสุทธิยังไม่ถึงขั้นต่ำสำหรับจ่ายเงิน"));
                return;
            }
            try {
                ShopPayout saved = payouts.insert(ShopPayout.prepare(payoutId, shop, scheduleId, policy.getFeePolicyId(),
                    policy.getFeeRate(), req.periodStart(), req.periodEnd(), items, user.userId(), now));
                created.add(PayoutDetail.of(saved, true));
            } catch (RuntimeException e) {
                release(payoutId);
                log.error("Saving payout for shop {} failed", shopId, e);
                skipped.add(new SkippedShop(shopId, "บันทึกรอบจ่ายเงินไม่สำเร็จ กรุณาลองใหม่"));
            }
        });
        if (created.isEmpty() && groups.isEmpty() && wanted.isEmpty()) {
            throw ApiException.conflict("NOTHING_TO_PREPARE", "ไม่มียอดที่ยืนยันแล้วและยังไม่ได้จ่ายร้านในช่วง "
                + req.periodStart() + " ถึง " + req.periodEnd());
        }
        return new PrepareResponse(created, skipped);
    }

    // ---------- ดูข้อมูล ----------

    private ShopPayout viewable(CurrentUser user, String payoutId) {
        user.require(Role.ADMIN, Role.OWNER, Role.SHOP);
        ShopPayout o = payouts.findById(payoutId).orElse(null);
        boolean ok = o != null && (user.hasAnyRole(Role.ADMIN, Role.OWNER)
            || (user.shopId() != null && user.shopId().equals(o.getShopId())));
        if (!ok) throw ApiException.notFound("ไม่พบรอบจ่ายเงิน " + payoutId);
        return o;
    }

    /** ADMIN/OWNER เห็นทุกร้าน, ผู้แทนร้านเห็นเฉพาะร้านตัวเอง */
    public PageResponse<PayoutRow> list(CurrentUser user, PayoutStatus status, String shopId, int page, int size) {
        user.require(Role.ADMIN, Role.OWNER, Role.SHOP);
        int p = Math.max(page, 0);
        int s = Math.min(Math.max(size, 1), 100);
        Criteria c = new Criteria();
        if (user.hasAnyRole(Role.ADMIN, Role.OWNER)) {
            if (shopId != null && !shopId.isBlank()) c = c.and("shopId").is(shopId.trim());
        } else {
            c = c.and("shopId").is(user.shopId());
        }
        if (status != null) c = c.and("status").is(status);
        Query q = query(c);
        long total = mongo.count(q, ShopPayout.class);
        q.with(Sort.by(Sort.Direction.DESC, "createdAt")).skip((long) p * s).limit(s);
        List<PayoutRow> rows = mongo.find(q, ShopPayout.class).stream().map(PayoutRow::of).toList();
        return new PageResponse<>(rows, p, s, total);
    }

    public PayoutDetail detail(CurrentUser user, String payoutId) {
        return PayoutDetail.of(viewable(user, payoutId), user.hasAnyRole(PROCESSORS));
    }

    public PayoutStats stats(CurrentUser user) {
        user.require(Role.ADMIN, Role.OWNER);
        List<ShopPayout> open = mongo.find(query(where("status").in(PayoutStatus.PREPARED, PayoutStatus.FAILED)), ShopPayout.class);
        LocalDateTime monthStart = today().withDayOfMonth(1).atStartOfDay();
        List<ShopPayout> paid = mongo.find(query(where("status").is(PayoutStatus.PAID).and("paidAt").gte(monthStart)), ShopPayout.class);
        return new PayoutStats(
            open.stream().filter(o -> o.getStatus() == PayoutStatus.PREPARED).count(),
            open.stream().filter(o -> o.getStatus() == PayoutStatus.FAILED).count(),
            PayoutCalculator.money(open.stream().map(ShopPayout::getNetAmount).reduce(BigDecimal.ZERO, BigDecimal::add)),
            paid.size(),
            PayoutCalculator.money(paid.stream().map(ShopPayout::getNetAmount).reduce(BigDecimal.ZERO, BigDecimal::add)));
    }

    public record ProofFile(InputStream data, String contentType) {}

    public ProofFile transferProof(CurrentUser user, String payoutId) {
        ShopPayout o = viewable(user, payoutId);
        if (o.getTransferProofFileId() == null) throw ApiException.notFound("รอบนี้ยังไม่มีหลักฐานการโอน");
        return proofs.open(o.getTransferProofFileId()).map(in -> new ProofFile(in, o.getTransferProofContentType()))
            .orElseThrow(() -> ApiException.notFound("ไม่พบไฟล์หลักฐานการโอน"));
    }

    // ---------- บันทึกผลการโอน ----------

    private ShopPayout requireProcessor(CurrentUser user, String payoutId) {
        user.require(PROCESSORS);
        return payouts.findById(payoutId).orElseThrow(() -> ApiException.notFound("ไม่พบรอบจ่ายเงิน " + payoutId));
    }

    private ShopPayout save(ShopPayout o) {
        try {
            return payouts.save(o);
        } catch (OptimisticLockingFailureException e) {
            throw ApiException.conflict("PAYOUT_ALREADY_UPDATED", "รอบนี้ถูกแก้ไขโดยผู้อื่นแล้ว กรุณาโหลดข้อมูลใหม่");
        }
    }

    public PayoutDetail recordTransfer(CurrentUser user, String payoutId, LocalDateTime paidAt, String reference,
                                       MultipartFile file, String note) {
        ShopPayout o = requireProcessor(user, payoutId);
        if (o.getStatus() == PayoutStatus.PAID) throw ApiException.conflict("PAYOUT_ALREADY_PAID", "รอบนี้บันทึกการโอนไปแล้ว");

        String ref = reference == null ? "" : reference.trim();
        if (ref.isEmpty()) throw ApiException.badRequest("TRANSFER_REFERENCE_REQUIRED", "กรุณาระบุเลขอ้างอิงการโอน");
        if (ref.length() > MAX_REFERENCE || !REFERENCE.matcher(ref).matches()) {
            throw ApiException.badRequest("TRANSFER_REFERENCE_INVALID",
                "เลขอ้างอิงใช้ได้เฉพาะ A-Z, 0-9 และ . _ / - ยาวไม่เกิน " + MAX_REFERENCE + " ตัวอักษร");
        }
        LocalDateTime now = LocalDateTime.now(clock);
        LocalDateTime at = (paidAt != null ? paidAt : now).truncatedTo(ChronoUnit.MINUTES);
        if (at.isAfter(now)) throw ApiException.badRequest("PAID_AT_IN_FUTURE", "วันเวลาที่โอนต้องไม่เป็นเวลาในอนาคต");
        LocalDateTime preparedAt = LocalDateTime.ofInstant(o.getCreatedAt(), zone()).truncatedTo(ChronoUnit.MINUTES);
        if (at.isBefore(preparedAt)) throw ApiException.badRequest("PAID_AT_BEFORE_PREPARED", "วันเวลาที่โอนต้องไม่ก่อนเวลาที่เตรียมยอด");
        String cleanNote = note == null || note.isBlank() ? null : note.trim();
        if (cleanNote != null && cleanNote.length() > MAX_NOTE) {
            throw ApiException.badRequest("NOTE_TOO_LONG", "หมายเหตุยาวได้ไม่เกิน " + MAX_NOTE + " ตัวอักษร");
        }
        TransferProofStorage.ProofUpload upload = proofs.validate(file);
        if (mongo.exists(query(where("transferReference").is(ref).and("_id").ne(payoutId)), ShopPayout.class)) {
            throw duplicateReference();
        }

        String fileId = proofs.store(upload, payoutId);
        o.recordTransfer(at, ref, "/api/payouts/" + payoutId + "/transfer-proof", fileId, upload.contentType(),
            cleanNote, user.userId(), Instant.now(clock));
        try {
            return PayoutDetail.of(save(o), true);
        } catch (DuplicateKeyException e) {
            proofs.delete(fileId);
            throw duplicateReference();
        } catch (RuntimeException e) {
            proofs.delete(fileId);
            throw e;
        }
    }

    private static ApiException duplicateReference() {
        return ApiException.conflict("DUPLICATE_TRANSFER_REFERENCE", "เลขอ้างอิงการโอนนี้ถูกใช้กับรอบอื่นแล้ว");
    }

    public PayoutDetail markFailed(CurrentUser user, String payoutId, FailRequest req) {
        ShopPayout o = requireProcessor(user, payoutId);
        o.markFailed(req.reason().trim(), user.userId(), Instant.now(clock));
        return PayoutDetail.of(save(o), true);
    }
}
