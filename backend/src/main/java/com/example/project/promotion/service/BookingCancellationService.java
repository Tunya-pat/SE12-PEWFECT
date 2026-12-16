package com.example.project.promotion.service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import com.example.project.external.booking.BookingCancelledEvent;
import com.example.project.external.catalog.CatalogBooking;
import com.example.project.external.catalog.CatalogGateway;
import com.example.project.promotion.model.Promotion;
import com.example.project.promotion.model.PromotionUsage;
import com.example.project.promotion.repository.PromotionRepository;
import com.example.project.promotion.repository.PromotionUsageRepository;

/**
 * การจองถูกยกเลิก → คืนสิ่งที่ลูกค้าใช้ไปกับการจองนั้น
 * <ul>
 *   <li>แต้มที่ใช้ลดราคา (REDEEM) → คืนเข้าบัญชีเป็นธุรกรรม REFUND</li>
 *   <li>สิทธิ์โปรโมชั่น → ลดจำนวนที่ใช้ไปของโปรโมชั่นลง 1 (ลูกค้าคนอื่นใช้สิทธิ์นี้ได้) และทำเครื่องหมายว่าคืนแล้ว</li>
 * </ul>
 * รายการเดิมไม่ถูกลบ ยอดสุทธิของการจองที่ยกเลิกจึงไม่เปลี่ยน (ระบบชำระเงิน/คืนเงินยังอ้างอิงยอดเดิมได้)
 * เรียกซ้ำได้ — คืนให้ครั้งเดียวต่อการจอง
 * แต้มที่ได้รับ (EARN) จากการจองที่ชำระครบแล้วไม่ถูกหักคืนในขั้นนี้
 */
@Service
public class BookingCancellationService {
    private static final Logger log = LoggerFactory.getLogger(BookingCancellationService.class);

    /** ผลการคืน — releasedPromotionCode = null คือไม่ได้ใช้โปรโมชั่นหรือคืนไปแล้ว */
    public record Release(String bookingId, int pointsRefunded, String releasedPromotionCode) {
        public boolean changed() {
            return pointsRefunded > 0 || releasedPromotionCode != null;
        }
    }

    private final PromotionUsageRepository usages;
    private final PromotionRepository promotions;
    private final PointsLedger ledger;
    private final CatalogGateway catalog;
    private final Clock clock;

    public BookingCancellationService(PromotionUsageRepository usages, PromotionRepository promotions, PointsLedger ledger,
                                      CatalogGateway catalog, Clock clock) {
        this.usages = usages;
        this.promotions = promotions;
        this.ledger = ledger;
        this.catalog = catalog;
        this.clock = clock;
    }

    /**
     * รับ event จากระบบจอง — ถ้าคืนไม่สำเร็จจะบันทึก log แต่ไม่ทำให้การยกเลิกการจองล้ม
     * (เรียก {@link #release} ซ้ำภายหลังได้)
     */
    @EventListener
    public void onBookingCancelled(BookingCancelledEvent event) {
        try {
            Release r = release(event.bookingId(), event.customerId());
            if (r.changed()) {
                log.info("Booking {} cancelled: refunded {} points, released promotion {}", r.bookingId(),
                        r.pointsRefunded(), r.releasedPromotionCode());
            }
        } catch (RuntimeException e) {
            log.error("Booking {} cancelled but releasing points/promotion failed", event.bookingId(), e);
        }
    }

    public synchronized Release release(String bookingId, String customerId) {
        Optional<PromotionUsage> usage = usages.findByBookingId(bookingId);
        String customer = customerId != null ? customerId
                : usage.map(PromotionUsage::customerId)
                        .or(() -> catalog.findBooking(bookingId).map(CatalogBooking::customerId))
                        .orElse(null);

        String releasedCode = usage.filter(u -> !u.isReleased()).map(this::releaseUsage).orElse(null);
        int refunded = customer == null ? 0 : ledger.refundRedeem(customer, bookingId);
        return new Release(bookingId, refunded, releasedCode);
    }

    private String releaseUsage(PromotionUsage u) {
        usages.save(u.released(LocalDateTime.now(clock)));
        return promotions.findById(u.promotionId())
                .map(p -> promotions.save(p.withUsedCount(Math.max(0, p.usedCount() - 1))))
                .map(Promotion::code)
                .orElse(u.promotionId());
    }
}
