package com.example.project.owner;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDateTime;
import java.time.LocalTime;
import org.junit.jupiter.api.Test;
import com.example.project.common.ApiException;
import com.example.project.admin.policy.model.PayoutFrequency;
import com.example.project.admin.policy.service.PayoutScheduleService;

/** S5 ShopPayout — คำนวณวันโอนเงินรอบถัดไป */
class PayoutScheduleServiceTest {
    private static final LocalTime T14 = LocalTime.of(14, 0);

    private static LocalDateTime next(PayoutFrequency f, Integer day, String now) {
        return PayoutScheduleService.nextPayoutDate(f, day, T14, LocalDateTime.parse(now));
    }

    @Test // รายสัปดาห์: โอนวันที่เลือก 14:00 / เลยเวลาตัดรอบแล้ว → สัปดาห์หน้า
    void weeklyUsesChosenWeekday() {
        // 2026-12-07 เป็นวันจันทร์
        assertThat(next(PayoutFrequency.WEEKLY, 5, "2026-12-07T10:00")).isEqualTo("2026-12-11T14:00");
        // วันศุกร์ก่อน 14:00 → วันนี้, หลัง 14:00 → ศุกร์หน้า
        assertThat(next(PayoutFrequency.WEEKLY, 5, "2026-12-11T13:59")).isEqualTo("2026-12-11T14:00");
        assertThat(next(PayoutFrequency.WEEKLY, 5, "2026-12-11T14:00")).isEqualTo("2026-12-18T14:00");
        // 0 = อาทิตย์
        assertThat(next(PayoutFrequency.WEEKLY, 0, "2026-12-07T10:00")).isEqualTo("2026-12-13T14:00");
    }

    @Test // รายวัน: ก่อน 14:00 → วันนี้, หลัง 14:00 → พรุ่งนี้
    void dailyRollsOverAfterCutoff() {
        assertThat(next(PayoutFrequency.DAILY, null, "2026-12-07T09:00")).isEqualTo("2026-12-07T14:00");
        assertThat(next(PayoutFrequency.DAILY, null, "2026-12-07T15:00")).isEqualTo("2026-12-08T14:00");
    }

    @Test // รายเดือน: โอนวันที่เลือก รวมกรณีข้ามปี (ธ.ค. → ม.ค.)
    void monthlyUsesChosenDayIncludingYearEnd() {
        assertThat(next(PayoutFrequency.MONTHLY, 1, "2026-11-15T10:00")).isEqualTo("2026-12-01T14:00");
        assertThat(next(PayoutFrequency.MONTHLY, 1, "2026-12-07T10:00")).isEqualTo("2027-01-01T14:00");
        assertThat(next(PayoutFrequency.MONTHLY, 15, "2026-12-07T10:00")).isEqualTo("2026-12-15T14:00");
        assertThat(next(PayoutFrequency.MONTHLY, 15, "2026-12-15T14:30")).isEqualTo("2027-01-15T14:00");
    }

    @Test // "สิ้นเดือน" ตามจำนวนวันจริงของเดือน (ก.พ. 28, ม.ค. 31)
    void endOfMonthFollowsMonthLength() {
        assertThat(next(PayoutFrequency.MONTHLY, -1, "2027-02-10T10:00")).isEqualTo("2027-02-28T14:00");
        assertThat(next(PayoutFrequency.MONTHLY, -1, "2026-12-31T15:00")).isEqualTo("2027-01-31T14:00");
    }

    @Test // ใช้เวลาโอนที่กำหนดเอง (09:30) แทนค่าเริ่มต้น 14:00
    void customTimeIsRespected() {
        var at9 = LocalTime.of(9, 30);
        assertThat(PayoutScheduleService.nextPayoutDate(PayoutFrequency.DAILY, null, at9, LocalDateTime.parse("2026-12-07T10:00")))
            .isEqualTo("2026-12-08T09:30");
    }

    @Test // ไม่ระบุวัน → ใช้ค่าเริ่มต้น (ศุกร์ / วันที่ 1) และวันที่ไม่ถูกต้องถูกปฏิเสธ (สัปดาห์ 7, เดือน 0 / 29)
    void invalidDaysAreRejectedAndDefaultsApplied() {
        assertThat(PayoutScheduleService.normalizeDay(PayoutFrequency.WEEKLY, null)).isEqualTo(5);
        assertThat(PayoutScheduleService.normalizeDay(PayoutFrequency.MONTHLY, null)).isEqualTo(1);
        assertThat(PayoutScheduleService.normalizeDay(PayoutFrequency.DAILY, 3)).isNull();
        assertThatThrownBy(() -> PayoutScheduleService.normalizeDay(PayoutFrequency.WEEKLY, 7)).isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> PayoutScheduleService.normalizeDay(PayoutFrequency.MONTHLY, 29)).isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> PayoutScheduleService.normalizeDay(PayoutFrequency.MONTHLY, 0)).isInstanceOf(ApiException.class);
    }
}
