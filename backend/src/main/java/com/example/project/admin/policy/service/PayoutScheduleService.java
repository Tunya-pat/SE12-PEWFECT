package com.example.project.admin.policy.service;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.YearMonth;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import java.util.Objects;
import org.springframework.stereotype.Service;
import com.example.project.admin.policy.dto.PayoutScheduleDtos.ChangeScheduleRequest;
import com.example.project.admin.policy.dto.PayoutScheduleDtos.PayoutScheduleResponse;
import com.example.project.admin.policy.model.PayoutFrequency;
import com.example.project.admin.policy.model.PayoutSchedule;
import com.example.project.admin.policy.repository.PayoutScheduleRepository;
import com.example.project.common.ApiException;

@Service
public class PayoutScheduleService {
    private static final int MAX_NOTE = 300;

    private final PayoutScheduleRepository repository;
    private final Clock clock;

    public PayoutScheduleService(PayoutScheduleRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    /** วันของเดือน (ym) ที่ตรงกับ payoutDay — -1 = วันสุดท้ายของเดือน */
    private static LocalDate dayInMonth(YearMonth ym, int payoutDay) {
        return payoutDay == PayoutSchedule.END_OF_MONTH ? ym.atEndOfMonth() : ym.atDay(Math.min(payoutDay, ym.lengthOfMonth()));
    }

    /**
     * วันโอนรอบถัดไปนับจาก now — ถ้าวันนี้เป็นวันโอนแต่เลยเวลาโอนแล้ว ให้เลื่อนไปรอบถัดไป
     * payoutDay: WEEKLY 0 (อาทิตย์) … 6 (เสาร์), MONTHLY 1–28 หรือ -1 (สิ้นเดือน), DAILY ไม่ใช้
     */
    public static LocalDateTime nextPayoutDate(PayoutFrequency frequency, Integer payoutDay, LocalTime time, LocalDateTime now) {
        boolean afterCutoff = !now.toLocalTime().isBefore(time);
        LocalDate today = now.toLocalDate();
        LocalDate date = switch (frequency) {
            case DAILY -> afterCutoff ? today.plusDays(1) : today;
            case WEEKLY -> {
                DayOfWeek dow = payoutDay == 0 ? DayOfWeek.SUNDAY : DayOfWeek.of(payoutDay);
                LocalDate d = today.with(TemporalAdjusters.nextOrSame(dow));
                yield d.equals(today) && afterCutoff ? d.plusWeeks(1) : d;
            }
            case MONTHLY -> {
                LocalDate d = dayInMonth(YearMonth.from(today), payoutDay);
                yield d.isBefore(today) || (d.equals(today) && afterCutoff) ? dayInMonth(YearMonth.from(today).plusMonths(1), payoutDay) : d;
            }
        };
        return date.atTime(time);
    }

    static LocalDateTime nextPayoutDate(PayoutSchedule s, LocalDateTime now) {
        return nextPayoutDate(s.getFrequency(), s.getPayoutDay(), s.getPayoutTime(), now);
    }

    /** รอบที่ใช้อยู่ — ถ้าวันโอนที่บันทึกไว้ผ่านไปแล้ว จะคำนวณรอบถัดไปให้ใหม่ */
    public PayoutSchedule requireActive() {
        PayoutSchedule s = repository.findFirstByActiveTrueOrderByCreatedAtDesc()
            .orElseThrow(() -> ApiException.notFound("ยังไม่ได้กำหนดรอบการจ่ายเงิน"));
        LocalDateTime now = LocalDateTime.now(clock);
        if (s.getNextPayoutDate() == null || s.getNextPayoutDate().isBefore(now)) {
            s.setNextPayoutDate(nextPayoutDate(s, now));
            repository.save(s);
        }
        return s;
    }

    public PayoutScheduleResponse active() {
        return PayoutScheduleResponse.of(requireActive());
    }

    public List<PayoutScheduleResponse> history() {
        return repository.findAllByOrderByCreatedAtDesc().stream().map(PayoutScheduleResponse::of).toList();
    }

    /** ตรวจและเติมค่าเริ่มต้นของวันโอน */
    public static Integer normalizeDay(PayoutFrequency frequency, Integer day) {
        return switch (frequency) {
            case DAILY -> null;
            case WEEKLY -> {
                int d = day == null ? PayoutSchedule.DEFAULT_WEEKDAY : day;
                if (d < 0 || d > 6) throw ApiException.badRequest("INVALID_PAYOUT_DAY", "วันโอนรายสัปดาห์ต้องเป็น 0 (อาทิตย์) ถึง 6 (เสาร์)");
                yield d;
            }
            case MONTHLY -> {
                int d = day == null ? PayoutSchedule.DEFAULT_MONTH_DAY : day;
                if (d != PayoutSchedule.END_OF_MONTH && (d < 1 || d > 28)) {
                    throw ApiException.badRequest("INVALID_PAYOUT_DAY", "วันโอนรายเดือนต้องเป็นวันที่ 1–28 หรือสิ้นเดือน");
                }
                yield d;
            }
        };
    }

    /** เปลี่ยนรอบ: ปิดรอบเดิมทั้งหมดแล้วสร้างรอบใหม่ (ถ้ารอบ วัน และเวลาเหมือนเดิม ไม่สร้างซ้ำ) */
    public PayoutScheduleResponse change(ChangeScheduleRequest request, String byUserId) {
        PayoutFrequency frequency = request.frequency();
        Integer day = normalizeDay(frequency, request.payoutDay());
        LocalTime time = request.payoutTime() == null ? PayoutSchedule.DEFAULT_TIME : request.payoutTime().withSecond(0).withNano(0);
        String note = request.note() == null || request.note().isBlank() ? null : request.note().trim();
        if (note != null && note.length() > MAX_NOTE) {
            throw ApiException.badRequest("NOTE_TOO_LONG", "หมายเหตุยาวได้ไม่เกิน " + MAX_NOTE + " ตัวอักษร");
        }

        List<PayoutSchedule> actives = repository.findByActiveTrue();
        if (actives.size() == 1) {
            PayoutSchedule cur = actives.get(0);
            if (cur.getFrequency() == frequency && Objects.equals(cur.getPayoutDay(), day) && cur.getPayoutTime().equals(time)) {
                return PayoutScheduleResponse.of(requireActive());
            }
        }
        Instant now = Instant.now(clock);
        actives.forEach(s -> s.deactivate(byUserId, now));
        repository.saveAll(actives);
        PayoutSchedule created = new PayoutSchedule(frequency, day, time, note,
            nextPayoutDate(frequency, day, time, LocalDateTime.now(clock)), true, byUserId, now);
        return PayoutScheduleResponse.of(repository.save(created));
    }
}
