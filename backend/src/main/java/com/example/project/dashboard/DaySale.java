package com.example.project.dashboard;

import java.math.BigDecimal;
import java.time.Instant;

/** รายการขายหนึ่งบรรทัดของวันที่เลือก (กดแท่งกราฟแล้วดูรายละเอียด) source: GROOMING / BOARDING / PRODUCT */
public record DaySale(String txId, String source, String shopId, String shopName, String label, BigDecimal amount, Instant at) {}
