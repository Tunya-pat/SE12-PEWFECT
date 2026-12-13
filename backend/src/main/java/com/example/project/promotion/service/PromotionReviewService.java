package com.example.project.promotion.service;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.stereotype.Service;
import com.example.project.common.ApiException;
import com.example.project.external.auth.CurrentUser;
import com.example.project.external.auth.Role;
import com.example.project.external.catalog.CatalogGateway;
import com.example.project.external.catalog.CatalogShop;
import com.example.project.promotion.dto.PromotionDtos.PromotionReviewResponse;
import com.example.project.promotion.dto.PromotionDtos.ReviewCheck;
import com.example.project.promotion.dto.PromotionDtos.UsageRecord;
import com.example.project.promotion.dto.ReviewVerdict;
import com.example.project.promotion.model.ApprovalStatus;
import com.example.project.promotion.model.Promotion;
import com.example.project.promotion.model.PromotionUsage;
import com.example.project.promotion.model.ReviewAction;
import com.example.project.promotion.model.ReviewLog;
import com.example.project.promotion.repository.PromotionRepository;
import com.example.project.promotion.repository.PromotionUsageRepository;
import com.example.project.promotion.support.Money;
import com.example.project.promotion.support.PromotionReviewProperties;
import com.example.project.promotion.support.PromotionReviewRules;

/**
 * แอดมิน: ตรวจสอบโปรโมชั่นของทุกร้าน
 * ผลตรวจตามเกณฑ์อัตโนมัติ (verdict) ช่วยตัดสินใจ แต่ผลที่มีผลจริงคือการอนุมัติ/ไม่อนุมัติ (approvalStatus)
 */
@Service
public class PromotionReviewService {
    private static final Role[] REVIEWERS = { Role.ADMIN};

    private final PromotionRepository promotions;
    private final PromotionUsageRepository usages;
    private final CatalogGateway catalog;
    private final PromotionReviewProperties reviewProps;
    private final Clock clock;

    public PromotionReviewService(PromotionRepository promotions, PromotionUsageRepository usages, CatalogGateway catalog,
                                  PromotionReviewProperties reviewProps, Clock clock) {
        this.promotions = promotions;
        this.usages = usages;
        this.catalog = catalog;
        this.reviewProps = reviewProps;
        this.clock = clock;
    }

    /**
     * โปรโมชั่นทุกร้าน เรียงรอตรวจก่อน แล้วตามผลตรวจอัตโนมัติ (ไม่เหมาะสม → ควรตรวจสอบ → เหมาะสม)
     *
     * @param q        ค้นจากชื่อ โค้ด รหัสโปรโมชั่น หรือชื่อร้าน
     * @param verdict  กรองตามผลตรวจอัตโนมัติ (null = ทั้งหมด)
     * @param approval กรองตามสถานะการอนุมัติ (null = ทั้งหมด)
     */
    public List<PromotionReviewResponse> list(CurrentUser user, String q, ReviewVerdict verdict, ApprovalStatus approval) {
        user.require(REVIEWERS);
        String query = q == null ? "" : q.trim().toLowerCase(Locale.ROOT);
        Map<String, String> serviceNames = catalog.allServiceNames();
        return promotions.findAll().stream()
                .map(p -> review(p, serviceNames))
                .filter(r -> verdict == null || r.verdict() == verdict)
                .filter(r -> approval == null || r.promotion().approvalStatus() == approval)
                .filter(r -> query.isEmpty() || matches(r, query))
                .sorted(Comparator.comparing((PromotionReviewResponse r) -> r.promotion().approvalStatus())
                        .thenComparing(PromotionReviewResponse::verdict, Comparator.reverseOrder())
                        .thenComparing(r -> r.promotion().promotionId()))
                .toList();
    }

    public PromotionReviewResponse get(CurrentUser user, String promotionId) {
        user.require(REVIEWERS);
        return review(find(promotionId), catalog.allServiceNames());
    }

    /**
     * อนุมัติ / ไม่อนุมัติ — ไม่อนุมัติต้องมีเหตุผล, อนุมัติโปรที่เกณฑ์อัตโนมัติว่า "ไม่เหมาะสม" ต้องมีเหตุผล
     * เปลี่ยนผลได้ (เช่น ยกเลิกการอนุมัติ) ทุกครั้งบันทึกลงประวัติ
     */
    public PromotionReviewResponse decide(CurrentUser user, String promotionId, ApprovalStatus decision, String note) {
        user.require(REVIEWERS);
        if (decision == ApprovalStatus.PENDING) {
            throw ApiException.badRequest("DECISION_INVALID", "ผลการตรวจต้องเป็น อนุมัติ หรือ ไม่อนุมัติ");
        }
        String reason = note == null ? "" : note.trim();
        PromotionReviewResponse current = review(find(promotionId), catalog.allServiceNames());
        Promotion p = current.promotion();
        if (p.approvalStatus() == decision) {
            throw ApiException.conflict("ALREADY_DECIDED", decision == ApprovalStatus.APPROVED
                    ? "โปรโมชั่นนี้อนุมัติไปแล้ว" : "โปรโมชั่นนี้ถูกตั้งเป็นไม่อนุมัติอยู่แล้ว");
        }
        if (decision == ApprovalStatus.REJECTED && reason.isEmpty()) {
            throw ApiException.badRequest("REASON_REQUIRED", "กรุณาระบุเหตุผลที่ไม่อนุมัติ เพื่อให้ร้านค้านำไปแก้ไข");
        }
        if (decision == ApprovalStatus.APPROVED && current.verdict() == ReviewVerdict.NOT_SUITABLE && reason.isEmpty()) {
            throw ApiException.badRequest("REASON_REQUIRED", "ผลตรวจอัตโนมัติระบุว่าไม่เหมาะสม กรุณาระบุเหตุผลที่อนุมัติ");
        }
        ReviewAction action = decision == ApprovalStatus.APPROVED ? ReviewAction.APPROVED : ReviewAction.REJECTED;
        ReviewLog log = new ReviewLog(action, user.name(), LocalDateTime.now(clock), reason.isEmpty() ? null : reason);
        Promotion saved = promotions.save(p.reviewed(decision, log));
        return review(saved, catalog.allServiceNames());
    }

    // ---------------------------------------------------------------------

    private Promotion find(String promotionId) {
        return promotions.findById(promotionId)
                .orElseThrow(() -> ApiException.notFound("ไม่พบโปรโมชั่น " + promotionId));
    }

    private PromotionReviewResponse review(Promotion p, Map<String, String> serviceNames) {
        CatalogShop shop = catalog.findShop(p.shopId()).orElse(null);
        List<ReviewCheck> checks = PromotionReviewRules.evaluate(p, shop, LocalDate.now(clock), reviewProps);
        List<UsageRecord> history = usages.findByPromotionId(p.promotionId()).stream()
                .sorted(Comparator.comparing(PromotionUsage::usedAt).reversed())
                .map(u -> new UsageRecord(u.usageId(), u.bookingId(), catalog.customerName(u.customerId()),
                        u.discountAmount(), u.usedAt(), u.releasedAt()))
                .toList();
        // การจองที่ยกเลิกแล้ว (คืนสิทธิ์) ไม่นับเป็นการใช้งาน แต่ยังแสดงในประวัติ
        List<UsageRecord> active = history.stream().filter(u -> u.releasedAt() == null).toList();
        BigDecimal total = Money.scale(active.stream().map(UsageRecord::discountAmount).reduce(BigDecimal.ZERO, BigDecimal::add));
        return new PromotionReviewResponse(p, shop == null ? "-" : shop.shopName(),
                p.eligibleServiceIds().stream().map(id -> serviceNames.getOrDefault(id, id)).toList(),
                PromotionReviewRules.verdictOf(checks), checks, active.size(), total, history);
    }

    private static boolean matches(PromotionReviewResponse r, String q) {
        Promotion p = r.promotion();
        return p.promotionName().toLowerCase(Locale.ROOT).contains(q)
                || p.code().toLowerCase(Locale.ROOT).contains(q)
                || p.promotionId().toLowerCase(Locale.ROOT).contains(q)
                || r.shopName().toLowerCase(Locale.ROOT).contains(q);
    }
}
