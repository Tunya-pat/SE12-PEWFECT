package com.example.project.promotion.service;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import org.bson.types.ObjectId;
import org.springframework.stereotype.Service;
import com.example.project.common.ApiException;
import com.example.project.external.auth.CurrentUser;
import com.example.project.external.auth.Role;
import com.example.project.external.catalog.CatalogGateway;
import com.example.project.external.catalog.CatalogShop;
import com.example.project.promotion.dto.PromotionDtos.PromotionPrecheck;
import com.example.project.promotion.dto.PromotionDtos.PromotionRequest;
import com.example.project.promotion.dto.PromotionDtos.ReviewCheck;
import com.example.project.promotion.dto.PromotionDtos.ShopServices;
import com.example.project.promotion.dto.ReviewVerdict;
import com.example.project.promotion.model.ApprovalStatus;
import com.example.project.promotion.model.DiscountType;
import com.example.project.promotion.model.Promotion;
import com.example.project.promotion.model.PromotionStatus;
import com.example.project.promotion.model.ReviewAction;
import com.example.project.promotion.model.ReviewLog;
import com.example.project.promotion.repository.PromotionRepository;
import com.example.project.promotion.support.Money;
import com.example.project.promotion.support.PromotionReviewProperties;
import com.example.project.promotion.support.PromotionReviewRules;

/**
 * ร้านค้า: จัดการโปรโมชั่นของร้านตัวเอง (ร้านมาจาก CurrentUser.shopId — แก้โปรของร้านอื่นไม่ได้)
 *
 * <p>อนุมัติแบบผสม: ทุกครั้งที่สร้าง/แก้ไข ระบบตรวจตามเกณฑ์อัตโนมัติ (PromotionReviewRules)</p>
 * <ul>
 *   <li>ผ่านทุกเกณฑ์ → ระบบอนุมัติให้ทันที (AUTO_APPROVED)</li>
 *   <li>มีเกณฑ์ที่ควรระวัง/ไม่ผ่าน → รอแอดมินตรวจ (PENDING) ลูกค้ายังไม่เห็น</li>
 *   <li>เคยถูกแอดมินไม่อนุมัติ → รอแอดมินทุกครั้ง แม้ผ่านเกณฑ์</li>
 *   <li>แค่เปิด/ปิดใช้งาน → ไม่ต้องตรวจใหม่</li>
 * </ul>
 */
@Service
public class PromotionService {
    /** ชื่อผู้อนุมัติเมื่อระบบอนุมัติให้อัตโนมัติ */
    public static final String SYSTEM_REVIEWER = "ระบบ (ตรวจอัตโนมัติ)";

    private final PromotionRepository promotions;
    private final CatalogGateway catalog;
    private final Clock clock;
    private final PromotionReviewProperties reviewProps;

    public PromotionService(PromotionRepository promotions, CatalogGateway catalog, Clock clock,
                            PromotionReviewProperties reviewProps) {
        this.promotions = promotions;
        this.catalog = catalog;
        this.clock = clock;
        this.reviewProps = reviewProps;
    }

    public ShopServices services(CurrentUser user) {
        CatalogShop shop = myShop(user);
        return new ShopServices(shop.shopId(), shop.shopName(), shop.services());
    }

    /** โปรโมชั่นของร้าน ล่าสุดก่อน */
    public List<Promotion> list(CurrentUser user) {
        CatalogShop shop = myShop(user);
        return promotions.findByShopId(shop.shopId()).stream()
                .sorted(Comparator.comparing(Promotion::promotionId).reversed())
                .toList();
    }

    public Promotion create(CurrentUser user, PromotionRequest req) {
        CatalogShop shop = myShop(user);
        validate(shop, req, null);
        Promotion promo = toPromotion(new ObjectId().toHexString(), shop.shopId(), resolveCode(req.code(), null), req, null)
                .submittedForReview(log(ReviewAction.SUBMITTED, shop));
        return promotions.save(autoReview(promo, shop));
    }

    public Promotion update(CurrentUser user, String promotionId, PromotionRequest req) {
        CatalogShop shop = myShop(user);
        Promotion existing = getOwned(shop, promotionId);
        validate(shop, req, promotionId);
        Promotion promo = toPromotion(promotionId, shop.shopId(), resolveCode(req.code(), existing), req, existing);
        // แก้เงื่อนไขแล้วต้องตรวจใหม่ (ถ้ายังรอตรวจอยู่ ไม่ต้องบันทึกการส่งตรวจซ้ำ)
        if (existing.approvalStatus() != ApprovalStatus.PENDING) {
            promo = promo.submittedForReview(log(ReviewAction.RESUBMITTED, shop));
        }
        return promotions.save(autoReview(promo, shop));
    }

    /** ตรวจเบื้องต้นก่อนบันทึก — ไม่บันทึกอะไร (promotionId = null คือสร้างใหม่) */
    public PromotionPrecheck precheck(CurrentUser user, String promotionId, PromotionRequest req) {
        CatalogShop shop = myShop(user);
        Promotion existing = promotionId == null || promotionId.isBlank() ? null : getOwned(shop, promotionId);
        validate(shop, req, existing == null ? null : promotionId);
        Promotion draft = toPromotion(existing == null ? "" : promotionId, shop.shopId(),
                resolveDraftCode(req.code(), existing), req, existing);
        List<ReviewCheck> checks = evaluate(draft, shop);
        ReviewVerdict verdict = PromotionReviewRules.verdictOf(checks);
        boolean adminRequired = wasRejectedByAdmin(draft);
        boolean auto = verdict == ReviewVerdict.SUITABLE && !adminRequired;
        String message = auto
                ? "ผ่านเกณฑ์ทุกข้อ บันทึกแล้วระบบจะอนุมัติให้ทันที"
                : adminRequired
                ? "โปรโมชั่นนี้เคยถูกผู้ดูแลระบบไม่อนุมัติ บันทึกแล้วต้องรอผู้ดูแลระบบตรวจสอบอีกครั้ง"
                : "มีเกณฑ์ที่ต้องให้ผู้ดูแลระบบตรวจสอบ ปรับตามรายการด้านล่างเพื่อให้อนุมัติอัตโนมัติ หรือบันทึกเพื่อส่งให้ผู้ดูแลระบบตรวจ";
        return new PromotionPrecheck(verdict, checks, auto, message);
    }

    public Promotion updateStatus(CurrentUser user, String promotionId, PromotionStatus status) {
        CatalogShop shop = myShop(user);
        return promotions.save(getOwned(shop, promotionId).withStatus(status));
    }

    // ---------------------------------------------------------------------

    private CatalogShop myShop(CurrentUser user) {
        user.require(Role.SHOP);
        if (user.shopId() == null) throw ApiException.forbidden("บัญชีนี้ไม่ได้ผูกกับร้านค้า");
        return catalog.findShop(user.shopId()).orElseThrow(() -> ApiException.notFound("ไม่พบร้านค้า " + user.shopId()));
    }

    /** รอตรวจ + ผ่านเกณฑ์ทุกข้อ + ไม่เคยถูกแอดมินไม่อนุมัติ → ระบบอนุมัติให้ */
    private Promotion autoReview(Promotion p, CatalogShop shop) {
        if (p.approvalStatus() != ApprovalStatus.PENDING || wasRejectedByAdmin(p)) return p;
        if (PromotionReviewRules.verdictOf(evaluate(p, shop)) != ReviewVerdict.SUITABLE) return p;
        return p.reviewed(ApprovalStatus.APPROVED,
                new ReviewLog(ReviewAction.AUTO_APPROVED, SYSTEM_REVIEWER, LocalDateTime.now(clock), null));
    }

    private List<ReviewCheck> evaluate(Promotion p, CatalogShop shop) {
        return PromotionReviewRules.evaluate(p, shop, LocalDate.now(clock), reviewProps);
    }

    private static boolean wasRejectedByAdmin(Promotion p) {
        return p.reviewHistory().stream().anyMatch(l -> l.action() == ReviewAction.REJECTED);
    }

    /** โค้ดสำหรับตรวจเบื้องต้น — ไม่สุ่มโค้ดใหม่ (ยังไม่บันทึก) */
    private static String resolveDraftCode(String requested, Promotion existing) {
        if (requested != null && !requested.isBlank()) return Promotion.normalizeCode(requested);
        return existing != null ? existing.code() : "(สร้างอัตโนมัติ)";
    }

    private ReviewLog log(ReviewAction action, CatalogShop shop) {
        return new ReviewLog(action, shop.shopName(), LocalDateTime.now(clock), null);
    }

    private Promotion getOwned(CatalogShop shop, String promotionId) {
        return promotions.findById(promotionId)
                .filter(p -> p.shopId().equals(shop.shopId()))
                .orElseThrow(() -> ApiException.notFound("ไม่พบโปรโมชั่น " + promotionId));
    }

    private void validate(CatalogShop shop, PromotionRequest req, String selfId) {
        if (req.discountType() == DiscountType.PERCENT && req.discountValue().compareTo(BigDecimal.valueOf(100)) > 0) {
            throw ApiException.badRequest("PERCENT_TOO_HIGH", "ส่วนลดแบบเปอร์เซ็นต์ต้องไม่เกิน 100%");
        }
        if (req.endDate().isBefore(req.startDate())) {
            throw ApiException.badRequest("PERIOD_INVALID", "วันที่สิ้นสุดต้องไม่ก่อนวันที่เริ่มต้น");
        }
        List<String> unknown = req.eligibleServiceIds().stream().filter(id -> !shop.serviceIds().contains(id)).toList();
        if (!unknown.isEmpty()) {
            throw ApiException.badRequest("UNKNOWN_SERVICE", "ร้านนี้ไม่มีบริการ: " + String.join(", ", unknown));
        }
        if (req.code() != null && !req.code().isBlank()) {
            String code = Promotion.normalizeCode(req.code());
            promotions.findByCode(code)
                    .filter(p -> !p.promotionId().equals(selfId))
                    .ifPresent(p -> {
                        throw ApiException.conflict("DUPLICATE_CODE", "โค้ด " + code
                                + " ถูกใช้แล้วกับโปรโมชั่น “" + p.promotionName() + "”");
                    });
        }
    }

    /** ใช้โค้ดที่ส่งมา / โค้ดเดิม / หรือสุ่มโค้ดใหม่ */
    private String resolveCode(String requested, Promotion existing) {
        if (requested != null && !requested.isBlank()) return Promotion.normalizeCode(requested);
        if (existing != null) return existing.code();
        String code;
        do {
            code = "PAW" + ThreadLocalRandom.current().nextInt(1000, 10000);
        } while (promotions.findByCode(code).isPresent());
        return code;
    }

    /** existing = โปรเดิม (null = สร้างใหม่) — คงจำนวนการใช้และข้อมูลการตรวจไว้ */
    private static Promotion toPromotion(String id, String shopId, String code, PromotionRequest r, Promotion existing) {
        Integer maxDiscount = r.discountType() == DiscountType.PERCENT ? r.maxDiscount() : null;
        return new Promotion(id, code, r.promotionName().trim(),
                r.description() == null ? "" : r.description().trim(),
                r.discountType(), Money.scale(r.discountValue()), r.minSpend(), maxDiscount,
                List.copyOf(r.eligibleServiceIds()), r.startDate(), r.endDate(), r.status(), r.usageLimit(),
                existing == null ? 0 : existing.usedCount(), shopId,
                existing == null ? ApprovalStatus.PENDING : existing.approvalStatus(),
                existing == null ? null : existing.reviewNote(),
                existing == null ? null : existing.reviewedBy(),
                existing == null ? null : existing.reviewedAt(),
                existing == null ? List.of() : existing.reviewHistory());
    }
}
