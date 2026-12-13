package com.example.project.promotion.support;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** จำนวนเงินทศนิยม 2 ตำแหน่ง ปัดครึ่งขึ้น */
public final class Money {
    public static final BigDecimal ZERO = of(0);

    private Money() {}

    public static BigDecimal of(long baht) {
        return BigDecimal.valueOf(baht).setScale(2, RoundingMode.HALF_UP);
    }

    public static BigDecimal scale(BigDecimal v) {
        return v.setScale(2, RoundingMode.HALF_UP);
    }

    public static BigDecimal max(BigDecimal a, BigDecimal b) {
        return a.compareTo(b) >= 0 ? a : b;
    }

    public static BigDecimal min(BigDecimal a, BigDecimal b) {
        return a.compareTo(b) <= 0 ? a : b;
    }
}
