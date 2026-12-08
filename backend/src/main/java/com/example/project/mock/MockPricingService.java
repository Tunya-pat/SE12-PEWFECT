package com.example.project.mock;

import java.math.BigDecimal;
import java.util.Map;
import org.springframework.stereotype.Component;
import com.example.project.external.booking.BookingInfo;
import com.example.project.external.pricing.PricingService;

/** ⚠️ MOCK — แทนระบบ S6 ชั่วคราว: ส่วนลดตายตัวต่อการจอง */
@Component
public class MockPricingService implements PricingService {
    /** bookingId → ส่วนลดรวม (เช่น 0842 ใช้ PAWFECT10 ลด ฿89) */
    private static final Map<String, BigDecimal> DISCOUNTS = Map.of("PWF-2569-0842", new BigDecimal("89"));

    @Override
    public BigDecimal netAmount(BookingInfo booking) {
        BigDecimal net = booking.totalPrice().subtract(DISCOUNTS.getOrDefault(booking.bookingId(), BigDecimal.ZERO));
        return net.max(BigDecimal.ZERO);
    }
}
