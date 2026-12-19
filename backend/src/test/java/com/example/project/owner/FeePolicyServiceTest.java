package com.example.project.owner;

import static org.assertj.core.api.Assertions.assertThat;

import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

import com.example.project.admin.policy.model.PlatformFeePolicy;
import com.example.project.admin.policy.service.FeePolicyService;
import com.example.project.admin.policy.model.PolicyState;

/** S5 ShopPayout — นโยบายค่าธรรมเนียมแพลตฟอร์ม */
class FeePolicyServiceTest {
    private static PlatformFeePolicy policy(String id, String rate, LocalDate effective, String createdAt) throws Exception {
        PlatformFeePolicy p = new PlatformFeePolicy(new BigDecimal(rate), effective, null, "OWN-001", Instant.parse(createdAt));
        Field f = PlatformFeePolicy.class.getDeclaredField("feePolicyId");
        f.setAccessible(true);
        f.set(p, id);
        return p;
    }

    @Test // ใช้นโยบายล่าสุดที่มีผลไม่เกินวันที่ถาม / ก่อนนโยบายแรกมีผล = ไม่มีนโยบาย
    void picksLatestPolicyNotAfterDate() throws Exception {
        var p1 = policy("P1", "10", LocalDate.of(2026, 7, 1), "2026-06-20T00:00:00Z");
        var p2 = policy("P2", "8.5", LocalDate.of(2026, 11, 1), "2026-10-20T00:00:00Z");
        var p3 = policy("P3", "9", LocalDate.of(2027, 1, 1), "2026-12-01T00:00:00Z");
        var all = List.of(p1, p2, p3);

        assertThat(FeePolicyService.effectiveAt(all, LocalDate.of(2026, 10, 31))).contains(p1);
        assertThat(FeePolicyService.effectiveAt(all, LocalDate.of(2026, 11, 1))).contains(p2);
        assertThat(FeePolicyService.effectiveAt(all, LocalDate.of(2027, 1, 1))).contains(p3);
        assertThat(FeePolicyService.effectiveAt(all, LocalDate.of(2026, 6, 30))).isEmpty();
    }

    @Test // มีผลวันเดียวกัน 2 นโยบาย → ใช้ตัวที่สร้างทีหลัง
    void sameEffectiveDateNewerCreatedWins() throws Exception {
        var older = policy("A", "10", LocalDate.of(2026, 12, 10), "2026-12-01T00:00:00Z");
        var newer = policy("B", "7", LocalDate.of(2026, 12, 10), "2026-12-02T00:00:00Z");
        assertThat(FeePolicyService.effectiveAt(List.of(older, newer), LocalDate.of(2026, 12, 10))).contains(newer);
    }

    @Test  // นโยบายที่ยกเลิกแล้วถูกข้าม และสถานะคำนวณถูก: ACTIVE / CANCELLED / SCHEDULED
    void cancelledPolicyIsIgnoredAndStateIsComputed() throws Exception {
        var p1 = policy("P1", "10", LocalDate.of(2026, 7, 1), "2026-06-20T00:00:00Z");
        var p2 = policy("P2", "8.5", LocalDate.of(2026, 11, 1), "2026-10-20T00:00:00Z");
        var future = policy("P3", "9", LocalDate.of(2027, 1, 1), "2026-12-01T00:00:00Z");
        var today = LocalDate.of(2026, 12, 7);
        p2.cancel("OWN-001", Instant.parse("2026-10-21T00:00:00Z"));

        var current = FeePolicyService.effectiveAt(List.of(p1, p2, future), today).orElseThrow();
        assertThat(current).isSameAs(p1);
        assertThat(FeePolicyService.stateOf(p1, current, today)).isEqualTo(PolicyState.ACTIVE);
        assertThat(FeePolicyService.stateOf(p2, current, today)).isEqualTo(PolicyState.CANCELLED);
        assertThat(FeePolicyService.stateOf(future, current, today)).isEqualTo(PolicyState.SCHEDULED);
    }
}
