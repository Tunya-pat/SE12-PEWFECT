package com.example.project.shop;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import com.example.project.shop.ShopPaymentDtos.*;
import com.example.project.common.ApiException;
import com.example.project.external.booking.BookingGateway;
import com.example.project.external.booking.BookingInfo;
import com.example.project.external.auth.CurrentUser;
import com.example.project.domain.payment.Payment;
import com.example.project.domain.payment.PaymentRepository;
import com.example.project.external.pricing.PricingService;
import com.example.project.external.auth.Role;
import com.example.project.external.shop.ShopGateway;
import com.example.project.external.shop.ShopInfo;

/**
 * หน้าติดตามการชำระเงินของร้านค้า (อ่านอย่างเดียว)
 * ผู้แทนร้านเห็นเฉพาะร้านของตัวเอง — shopId ใน URL ต้องตรงกับร้านของผู้ใช้ (ไม่เชื่อค่าจากหน้าเว็บอย่างเดียว)
 */
@Service
public class ShopPaymentService {
    private final BookingGateway bookings;
    private final PaymentRepository payments;
    private final PricingService pricing;
    private final ShopGateway shops;

    public ShopPaymentService(BookingGateway bookings, PaymentRepository payments, PricingService pricing, ShopGateway shops) {
        this.bookings = bookings;
        this.payments = payments;
        this.pricing = pricing;
        this.shops = shops;
    }

    private ShopInfo requireShop(CurrentUser user, String shopId) {
        user.require(Role.SHOP, Role.ADMIN, Role.OWNER);
        if (!user.hasAnyRole(Role.ADMIN, Role.OWNER) && !shopId.equals(user.shopId())) {
            throw ApiException.forbidden("ดูข้อมูลได้เฉพาะร้านของตัวเอง");
        }
        return shops.findById(shopId).orElseThrow(() -> ApiException.notFound("ไม่พบร้าน " + shopId));
    }

    private ShopBookingPayment view(BookingInfo b, List<Payment> list) {
        BigDecimal net = pricing.netAmount(b);
        return ShopBookingPayment.of(b, net, ShopPaymentView.of(net, list));
    }

    /** ?status=CONFIRMED&from=2026-12-01&to=2026-12-31&q=โมจิ (ทุกตัวไม่บังคับ; from/to = วันนัด) */
    public ShopBookingPaymentList list(CurrentUser user, String shopId, ShopPayStatus status, LocalDate from, LocalDate to, String q) {
        ShopInfo shop = requireShop(user, shopId);
        if (from != null && to != null && from.isAfter(to)) throw ApiException.badRequest("DATE_RANGE_INVALID", "วันที่เริ่มต้องไม่อยู่หลังวันที่สิ้นสุด");
        Map<String, List<Payment>> byBooking = payments.findByShopIdOrderByCreatedAtAsc(shopId).stream()
            .collect(Collectors.groupingBy(Payment::getBookingId));
        List<ShopBookingPayment> all = bookings.findByShopId(shopId).stream()
            .map(b -> view(b, byBooking.getOrDefault(b.bookingId(), List.of())))
            .sorted(Comparator.comparing((ShopBookingPayment v) -> v.booking().appointmentAt()).reversed())
            .toList();

        Map<ShopPayStatus, Long> counts = new EnumMap<>(ShopPayStatus.class);
        for (ShopPayStatus s : ShopPayStatus.values()) counts.put(s, all.stream().filter(v -> v.overall() == s).count());

        String needle = q == null ? "" : q.trim().toLowerCase();
        List<ShopBookingPayment> items = all.stream().filter(v -> {
            ShopBooking b = v.booking();
            LocalDate day = b.appointmentAt().toLocalDate();
            return (status == null || v.overall() == status)
                && (from == null || !day.isBefore(from)) && (to == null || !day.isAfter(to))
                && (needle.isEmpty() || (b.bookingId() + " " + b.customerName() + " " + b.petName() + " " + b.serviceName())
                    .toLowerCase().contains(needle));
        }).toList();
        return new ShopBookingPaymentList(new ShopInfoResponse(shop.shopId(), shop.name()), counts, all.size(), items);
    }

    public ShopBookingPaymentDetail detail(CurrentUser user, String shopId, String bookingId) {
        requireShop(user, shopId);
        BookingInfo b = bookings.findById(bookingId).filter(x -> x.shopId().equals(shopId))
            .orElseThrow(() -> ApiException.notFound("ไม่พบการจอง " + bookingId + " ของร้านนี้"));
        List<Payment> list = payments.findByBookingIdOrderByCreatedAtAsc(bookingId);
        return new ShopBookingPaymentDetail(view(b, list), list.stream().map(ShopPayment::of).toList());
    }
}
