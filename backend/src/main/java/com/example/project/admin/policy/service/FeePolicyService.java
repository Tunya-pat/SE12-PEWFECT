package com.example.project.admin.policy.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;
import com.example.project.admin.policy.dto.FeePolicyDtos.CreateFeePolicyRequest;
import com.example.project.admin.policy.dto.FeePolicyDtos.FeePolicyResponse;
import com.example.project.admin.policy.model.PlatformFeePolicy;
import com.example.project.admin.policy.repository.PlatformFeePolicyRepository;
import com.example.project.common.ApiException;
import com.example.project.admin.policy.model.*;

@Service
public class FeePolicyService {
    /** ลำดับความสำคัญ: วันที่มีผลล่าสุดก่อน ถ้าวันเดียวกัน ตัวที่สร้างทีหลังชนะ */
    static final Comparator<PlatformFeePolicy> NEWEST_FIRST = Comparator
        .comparing(PlatformFeePolicy::getEffectiveDate).reversed()
        .thenComparing(PlatformFeePolicy::getCreatedAt, Comparator.reverseOrder());

    private final PlatformFeePolicyRepository repository;
    private final Clock clock;

    public FeePolicyService(PlatformFeePolicyRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    /** นโยบายที่มีผล ณ วันที่กำหนด (ใช้ตอนคำนวณค่าธรรมเนียมของรอบจ่ายเงิน) */
    public static Optional<PlatformFeePolicy> effectiveAt(List<PlatformFeePolicy> policies, LocalDate date) {
        return policies.stream()
            .filter(PlatformFeePolicy::isActive)
            .filter(p -> !p.getEffectiveDate().isAfter(date))
            .sorted(NEWEST_FIRST)
            .findFirst();
    }

    public static PolicyState stateOf(PlatformFeePolicy p, PlatformFeePolicy current, LocalDate today) {
        if (!p.isActive()) return PolicyState.CANCELLED;
        if (current != null && p.getFeePolicyId().equals(current.getFeePolicyId())) return PolicyState.ACTIVE;
        return p.getEffectiveDate().isAfter(today) ? PolicyState.SCHEDULED : PolicyState.ENDED;
    }

    public List<FeePolicyResponse> list() {
        List<PlatformFeePolicy> all = repository.findAllByOrderByEffectiveDateDescCreatedAtDesc();
        LocalDate today = LocalDate.now(clock);
        PlatformFeePolicy current = effectiveAt(all, today).orElse(null);
        return all.stream().map(p -> FeePolicyResponse.of(p, stateOf(p, current, today))).toList();
    }

    public PlatformFeePolicy requireEffectiveAt(LocalDate date) {
        return effectiveAt(repository.findAll(), date)
            .orElseThrow(() -> ApiException.notFound("ยังไม่มีนโยบายค่าธรรมเนียมที่มีผล ณ วันที่ " + date));
    }

    public FeePolicyResponse current(LocalDate date) {
        LocalDate at = date != null ? date : LocalDate.now(clock);
        PlatformFeePolicy p = requireEffectiveAt(at);
        return FeePolicyResponse.of(p, stateOf(p, requireEffectiveAt(LocalDate.now(clock)), LocalDate.now(clock)));
    }

    public FeePolicyResponse create(CreateFeePolicyRequest req, String byUserId) {
        LocalDate today = LocalDate.now(clock);
        if (req.effectiveDate().isBefore(today)) {
            throw ApiException.badRequest("EFFECTIVE_DATE_IN_PAST", "วันที่มีผลต้องเป็นวันนี้หรือหลังจากนี้");
        }
        BigDecimal rate = req.feeRate().setScale(2, RoundingMode.HALF_UP);
        String note = req.note() == null || req.note().isBlank() ? null : req.note().trim();
        PlatformFeePolicy saved = repository.save(new PlatformFeePolicy(rate, req.effectiveDate(), note, byUserId, Instant.now(clock)));
        return list().stream().filter(r -> r.feePolicyId().equals(saved.getFeePolicyId())).findFirst().orElseThrow();
    }

    /** ยกเลิกได้เฉพาะนโยบายที่ยังไม่ถึงวันมีผล — นโยบายที่เคยมีผลแล้วต้องเก็บไว้เป็นหลักฐาน */
    public FeePolicyResponse cancel(String id, String byUserId) {
        PlatformFeePolicy p = repository.findById(id).orElseThrow(() -> ApiException.notFound("ไม่พบนโยบาย " + id));
        if (!p.isActive()) throw ApiException.conflict("ALREADY_CANCELLED", "นโยบายนี้ถูกยกเลิกไปแล้ว");
        if (!p.getEffectiveDate().isAfter(LocalDate.now(clock))) {
            throw ApiException.conflict("POLICY_ALREADY_EFFECTIVE", "ยกเลิกได้เฉพาะนโยบายที่ยังไม่ถึงวันมีผล");
        }
        p.cancel(byUserId, Instant.now(clock));
        repository.save(p);
        return list().stream().filter(r -> r.feePolicyId().equals(id)).findFirst().orElseThrow();
    }
}
