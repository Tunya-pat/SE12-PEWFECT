package com.example.project.promotion.support;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.util.Locale;

/** จัดรูปแบบวันที่ (พ.ศ.) และจำนวนเงินเป็นภาษาไทย */
public final class ThaiFormat {

    private static final String[] MONTHS = {
            "ม.ค.", "ก.พ.", "มี.ค.", "เม.ย.", "พ.ค.", "มิ.ย.",
            "ก.ค.", "ส.ค.", "ก.ย.", "ต.ค.", "พ.ย.", "ธ.ค."
    };

    private ThaiFormat() {}

    /** 2026-12-05 → "5 ธ.ค. 2569" */
    public static String date(LocalDate d) {
        return d.getDayOfMonth() + " " + MONTHS[d.getMonthValue() - 1] + " " + (d.getYear() + 543);
    }

    /** "1 – 31 ธ.ค. 2569" */
    public static String range(LocalDate start, LocalDate end) {
        if (start.getYear() == end.getYear() && start.getMonth() == end.getMonth()) {
            return start.getDayOfMonth() + " – " + date(end);
        }
        if (start.getYear() == end.getYear()) {
            return start.getDayOfMonth() + " " + MONTHS[start.getMonthValue() - 1] + " – " + date(end);
        }
        return date(start) + " – " + date(end);
    }

    /** 1200 → "฿1,200" */
    public static String baht(int amount) {
        return "฿" + NumberFormat.getIntegerInstance(Locale.US).format(amount);
    }

    /** 89.00 → "฿89", 12.5 → "฿12.50" */
    public static String baht(BigDecimal amount) {
        return "฿" + number(amount);
    }

    /** 10.00 → "10", 12.5 → "12.50" */
    public static String number(BigDecimal v) {
        boolean whole = v.stripTrailingZeros().scale() <= 0;
        DecimalFormat f = new DecimalFormat(whole ? "#,##0" : "#,##0.00", DecimalFormatSymbols.getInstance(Locale.US));
        return f.format(v);
    }
}
