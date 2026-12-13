package com.example.project.promotion.service;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.bson.types.ObjectId;
import org.springframework.stereotype.Service;
import com.example.project.common.ApiException;
import com.example.project.external.auth.CurrentUser;
import com.example.project.external.auth.Role;
import com.example.project.external.catalog.CatalogBooking;
import com.example.project.external.catalog.CatalogGateway;
import com.example.project.payment.repository.PaymentRepository;
import com.example.project.payment.model.PaymentStatus;
import com.example.project.promotion.dto.BookingPromoDtos.AppliedDiscount;
import com.example.project.promotion.dto.BookingPromoDtos.ApplyDiscountRequest;
import com.example.project.promotion.dto.BookingPromoDtos.BookingPromotion;
import com.example.project.promotion.dto.BookingPromoDtos.BookingSummary;
import com.example.project.promotion.dto.BookingPromoDtos.PromoBookingView;
import com.example.project.promotion.dto.BookingPromoDtos.PromoValidationResult;
import com.example.project.promotion.dto.LoyaltyDtos.MyPoints;
import com.example.project.promotion.dto.LoyaltyDtos.PointHistory;
import com.example.project.promotion.model.LoyaltyRule;
import com.example.project.promotion.model.PointTransaction;
import com.example.project.promotion.model.Promotion;
import com.example.project.promotion.model.PromotionUsage;
import com.example.project.promotion.repository.PointTransactionRepository;
import com.example.project.promotion.repository.PromotionRepository;
import com.example.project.promotion.repository.PromotionUsageRepository;
import com.example.project.promotion.service.BookingDiscounts.Discounts;
import com.example.project.promotion.support.Money;
import com.example.project.promotion.support.PromotionEligibility;
import com.example.project.promotion.support.PromotionEligibility.Failure;

/**
 * ลูกค้า: เลือกโปรโมชั่นและใช้แต้มกับการจองในหน้าชำระเงิน
 *
 * <p>เลือกแล้วบันทึกทันที (PromotionUsage + PointTransaction REDEEM) เพื่อให้ยอดที่ต้องโอนในระบบชำระเงินถูกต้อง
 * เปลี่ยนได้จนกว่าจะส่งสลิปงวดแรก — แต้มที่ได้รับ (EARN) ให้ทีหลังเมื่อชำระครบ (PointsEarningListener)
 * ระบบนี้ไม่เปลี่ยนสถานะการจอง (เป็นงานของระบบจองและระบบชำระเงิน)</p>
 */
@Service
public class BookingPromoService {
    private final CatalogGateway catalog;
    private final PromotionRepository promotions;
    private final PromotionUsageRepository usages;
    private final PointTransactionRepository transactions;
    private final PaymentRepository payments;
    private final LoyaltyRuleService ruleService;
    private final PointsLedger ledger;
    private final BookingDiscounts discounts;
    private final Clock clock;

    public BookingPromoService(CatalogGateway catalog, PromotionRepository promotions, PromotionUsageRepository usages,
                               PointTransactionRepository transactions, PaymentRepository payments,
                               LoyaltyRuleService ruleService, PointsLedger ledger, BookingDiscounts discounts,
                               Clock clock) {
        this.catalog = catalog;
        this.promotions = promotions;
        this.usages = usages;
        this.transactions = transactions;
        this.payments = payments;
        this.ruleService = ruleService;
        this.ledger = ledger;
        this.discounts = discounts;
        this.clock = clock;
    }

    /** ข้อมูลหน้าชำระเงิน: โปรโมชั่นของร้าน (ใช้ได้ก่อน) แต้มคงเหลือ กติกา และส่วนลดที่ใช้อยู่ */
    public PromoBookingView view(CurrentUser user, String bookingId) {
        CatalogBooking booking = ownedBooking(user, bookingId);
        Map<String, String> names = catalog.allServiceNames();
        Discounts current = discounts.of(bookingId);
        List<BookingPromotion> promos = promotions.findByShopId(booking.shopId()).stream()
                .filter(Promotion::isLive)
                .map(p -> toBookingPromotion(asIfNotUsedBy(p, current), booking, names))
                .sorted(Comparator.comparing(BookingPromotion::eligible).reversed()
                        .thenComparing(BookingPromotion::discountAmount, Comparator.reverseOrder()))
                .toList();
        Optional<LoyaltyRule> rule = ruleService.activeRule();
        String shopName = catalog.findShop(booking.shopId()).map(s -> s.shopName()).orElse(booking.shopId());
        BookingSummary summary = new BookingSummary(booking.bookingId(), shopName, booking.petName(),
                booking.serviceIds().stream().map(id -> names.getOrDefault(id, id)).toList(),
                booking.appointmentAt(), Money.scale(booking.amount()), booking.status());
        String lockedReason = lockedReason(booking);
        return new PromoBookingView(summary, promos, ledger.balance(booking.customerId()), rule.orElse(null),
                applied(current, booking, rule.orElse(null)), lockedReason != null, lockedReason);
    }

    /** ลูกค้ากรอกโค้ดเอง — ตอบว่าใช้ได้ไหมและลดเท่าไร (ยังไม่บันทึก) */
    public PromoValidationResult validateCode(CurrentUser user, String bookingId, String code) {
        CatalogBooking booking = ownedBooking(user, bookingId);
        Optional<Promotion> found = promotions.findByCode(Promotion.normalizeCode(code))
                .filter(p -> p.shopId().equals(booking.shopId()))
                // ยังไม่อนุมัติ = ถือว่าลูกค้ายังไม่รู้จักโค้ดนี้
                .filter(Promotion::isLive);
        if (found.isEmpty()) {
            return new PromoValidationResult(false, null, Money.ZERO, "ไม่พบโค้ดส่วนลดนี้", "NOT_FOUND");
        }
        Map<String, String> names = catalog.allServiceNames();
        Promotion promo = asIfNotUsedBy(found.get(), discounts.of(bookingId));
        BookingPromotion view = toBookingPromotion(promo, booking, names);
        Optional<Failure> failure = PromotionEligibility.firstFailure(promo, booking, today(), names);
        if (failure.isPresent()) {
            return new PromoValidationResult(false, view, Money.ZERO, failure.get().message(), failure.get().code());
        }
        return new PromoValidationResult(true, view, view.discountAmount(),
                "ใช้โปรโมชั่น “" + promo.promotionName() + "” ได้", null);
    }

    /**
     * ตั้งโปรโมชั่นและแต้มที่ใช้กับการจอง (แทนที่ของเดิม) — ตรวจทุกเงื่อนไขก่อน แล้วค่อยบันทึก
     * ถ้าไม่ผ่าน ส่วนลดเดิมยังอยู่ครบ
     */
    public synchronized PromoBookingView apply(CurrentUser user, String bookingId, ApplyDiscountRequest req) {
        CatalogBooking booking = ownedBooking(user, bookingId);
        String locked = lockedReason(booking);
        if (locked != null) throw ApiException.conflict("DISCOUNT_LOCKED", locked);

        Discounts current = discounts.of(bookingId);
        BigDecimal base = Money.scale(booking.amount());

        // 1) โปรโมชั่น
        Promotion promo = null;
        BigDecimal promoDiscount = Money.ZERO;
        if (req.promotionId() != null && !req.promotionId().isBlank()) {
            promo = promotions.findById(req.promotionId())
                    .filter(p -> p.shopId().equals(booking.shopId()))
                    .orElseThrow(() -> ApiException.badRequest("PROMOTION_NOT_FOUND", "ไม่พบโปรโมชั่นที่เลือก"));
            Promotion check = asIfNotUsedBy(promo, current);
            Optional<Failure> failure = PromotionEligibility.firstFailure(check, booking, today(), catalog.allServiceNames());
            if (failure.isPresent()) throw ApiException.badRequest(failure.get().code(), failure.get().message());
            promoDiscount = PromotionEligibility.discountFor(promo, base);
        }

        // 2) แต้ม (ตามกติกาที่เปิดใช้งาน) — แต้มที่ใช้ได้ = คงเหลือ + ที่ใช้กับการจองนี้อยู่
        int points = req.pointsRedeemed();
        LoyaltyRule rule = null;
        BigDecimal pointsDiscount = Money.ZERO;
        if (points > 0) {
            rule = ruleService.activeRule().orElseThrow(() ->
                    ApiException.badRequest("NO_LOYALTY_RULE", "ยังไม่มีกติกาคะแนนที่เปิดใช้งาน จึงใช้แต้มไม่ได้"));
            int available = ledger.balance(booking.customerId()) + current.pointsRedeemed();
            if (points < rule.minRedeemPoints()) {
                throw ApiException.badRequest("POINTS_BELOW_MIN", "ต้องใช้แต้มอย่างน้อย " + rule.minRedeemPoints() + " แต้ม");
            }
            if (points > rule.maxRedeemPoints()) {
                throw ApiException.badRequest("POINTS_ABOVE_MAX", "ใช้แต้มได้สูงสุด " + rule.maxRedeemPoints() + " แต้มต่อการจอง");
            }
            if (points > available) {
                throw ApiException.badRequest("POINTS_INSUFFICIENT", "แต้มสะสมไม่เพียงพอ (ใช้ได้ " + available + " แต้ม)");
            }
            pointsDiscount = BookingDiscounts.pointsValue(rule, points);
            if (pointsDiscount.compareTo(base.subtract(promoDiscount)) > 0) {
                throw ApiException.badRequest("POINTS_EXCEED_PRICE", "ส่วนลดจากแต้มเกินยอดที่ต้องชำระ");
            }
        }

        // 3) บันทึก — คืนของเดิมก่อน แล้วบันทึกของใหม่
        LocalDateTime now = LocalDateTime.now(clock);
        usages.findByBookingId(bookingId).ifPresent(u -> {
            usages.deleteById(u.usageId());
            promotions.findById(u.promotionId()).ifPresent(p -> promotions.save(p.withUsedCount(p.usedCount() - 1)));
        });
        ledger.releaseRedeem(booking.customerId(), bookingId);
        if (promo != null) {
            usages.save(new PromotionUsage(new ObjectId().toHexString(), promoDiscount, now, promo.promotionId(),
                    bookingId, booking.customerId(), null));
            Promotion latest = promotions.findById(promo.promotionId()).orElse(promo);
            promotions.save(latest.withUsedCount(latest.usedCount() + 1));
        }
        if (points > 0) ledger.redeem(booking.customerId(), bookingId, points, rule.ruleId());
        return view(user, bookingId);
    }

    /** แต้มและประวัติแต้มของลูกค้าที่ login อยู่ (ล่าสุดก่อน) */
    public MyPoints myPoints(CurrentUser user) {
        user.require(Role.CUSTOMER);
        int balance = ledger.balance(user.userId());
        List<PointHistory> history = ledger.accountId(user.userId())
                .map(transactions::findByLoyaltyAccountId).orElse(List.of()).stream()
                .sorted(Comparator.comparing(PointTransaction::createdAt).reversed())
                .map(t -> new PointHistory(t.pointTransactionId(), t.points(), t.transactionType(), t.bookingId(), t.createdAt()))
                .toList();
        return new MyPoints(user.userId(), balance, ruleService.activeRule().orElse(null), history);
    }

    // ---------------------------------------------------------------------

    private LocalDate today() {
        return LocalDate.now(clock);
    }

    private CatalogBooking ownedBooking(CurrentUser user, String bookingId) {
        user.require(Role.CUSTOMER);
        return catalog.findBooking(bookingId)
                .filter(b -> b.customerId().equals(user.userId()))
                .orElseThrow(() -> ApiException.notFound("ไม่พบการจอง " + bookingId));
    }

    /** เหตุผลที่เปลี่ยนส่วนลดไม่ได้ (null = เปลี่ยนได้) — ยอดมัดจำคิดจากยอดสุทธิ จึงห้ามเปลี่ยนหลังส่งสลิป */
    private String lockedReason(CatalogBooking booking) {
        if (booking.isCancelled()) {
            int refunded = ledger.refundOf(booking.bookingId()).map(PointTransaction::points).orElse(0);
            return "การจองถูกยกเลิกแล้ว" + (refunded > 0 ? " — คืน " + refunded + " แต้มเข้าบัญชีแล้ว" : "")
                    + (usages.findByBookingId(booking.bookingId()).filter(PromotionUsage::isReleased).isPresent()
                            ? " และคืนสิทธิ์โปรโมชั่นแล้ว" : "");
        }
        if (!booking.isPendingPayment()) return "การจองนี้ไม่ได้อยู่ในสถานะรอชำระเงิน";
        boolean paid = payments.findByBookingIdOrderByCreatedAtAsc(booking.bookingId()).stream()
                .anyMatch(p -> p.getStatus() != PaymentStatus.REJECTED);
        return paid ? "ส่งสลิปชำระเงินแล้ว เปลี่ยนโปรโมชั่นหรือแต้มไม่ได้" : null;
    }

    /** ตรวจสิทธิ์คงเหลือโดยไม่นับการใช้ของการจองนี้เอง (ลูกค้ากดเลือกโปรเดิมซ้ำต้องไม่ติด "สิทธิ์เต็ม") */
    private static Promotion asIfNotUsedBy(Promotion p, Discounts current) {
        return p.promotionId().equals(current.promotionId()) ? p.withUsedCount(p.usedCount() - 1) : p;
    }

    private static AppliedDiscount applied(Discounts d, CatalogBooking booking, LoyaltyRule rule) {
        BigDecimal net = d.netOf(booking.amount());
        return new AppliedDiscount(d.promotionId(), d.code(), d.promoDiscount(), d.pointsRedeemed(), d.pointsDiscount(),
                net, BookingDiscounts.pointsToEarn(rule, net));
    }

    private BookingPromotion toBookingPromotion(Promotion p, CatalogBooking b, Map<String, String> names) {
        Optional<Failure> failure = PromotionEligibility.firstFailure(p, b, today(), names);
        return new BookingPromotion(p.promotionId(), p.code(), p.promotionName(), p.description(), p.discountType(),
                p.discountValue(), p.minSpend(), p.maxDiscount(),
                p.eligibleServiceIds().stream().map(id -> names.getOrDefault(id, id)).toList(),
                p.endDate(), failure.isEmpty(), failure.map(Failure::message).orElse(null),
                PromotionEligibility.discountFor(p, b.amount()));
    }
}
