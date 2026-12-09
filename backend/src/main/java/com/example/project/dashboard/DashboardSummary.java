package com.example.project.dashboard;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/** ข้อมูลสรุปรายได้สำหรับหน้า Dashboard (bySource คีย์: GROOMING, BOARDING, PRODUCT) */
public record DashboardSummary(
        BigDecimal totalRevenue,
        BigDecimal previousRevenue,
        long transactionCount,
        long shopCount,
        long productCount,
        Map<String, BigDecimal> bySource,
        List<DailyPoint> daily,
        List<ShopRevenue> topShops) {

    /** รายได้ของวันหนึ่ง: ยอดรวม จำนวนรายการ และแยกตามประเภท (ใช้วาดแท่งซ้อนสีและแสดงเมื่อกดแท่ง) */
    public record DailyPoint(String date, BigDecimal amount, long count, Map<String, BigDecimal> bySource) {}

    public record ShopRevenue(String shopId, String shopName, BigDecimal amount, long count) {}
}
