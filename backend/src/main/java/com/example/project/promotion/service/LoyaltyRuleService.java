package com.example.project.promotion.service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import org.bson.types.ObjectId;
import org.springframework.stereotype.Service;
import com.example.project.common.ApiException;
import com.example.project.external.auth.CurrentUser;
import com.example.project.external.auth.Role;
import com.example.project.promotion.dto.LoyaltyDtos.LoyaltyRuleRequest;
import com.example.project.promotion.dto.LoyaltyDtos.LoyaltyRuleView;
import com.example.project.promotion.model.LoyaltyRule;
import com.example.project.promotion.model.LoyaltyRuleStatus;
import com.example.project.promotion.model.PointTransaction;
import com.example.project.promotion.model.TransactionType;
import com.example.project.promotion.repository.LoyaltyRuleRepository;
import com.example.project.promotion.repository.PointTransactionRepository;
import com.example.project.promotion.support.Money;

/** แอดมิน: กติกาคะแนนสะสม (ใช้ทั้งการได้แต้มและการใช้แต้ม) — เปิดใช้งานได้ทีละ 1 กติกา */
@Service
public class LoyaltyRuleService {
    private final LoyaltyRuleRepository rules;
    private final PointTransactionRepository transactions;
    private final Clock clock;

    public LoyaltyRuleService(LoyaltyRuleRepository rules, PointTransactionRepository transactions, Clock clock) {
        this.rules = rules;
        this.transactions = transactions;
        this.clock = clock;
    }

    /** ประวัติกติกาทั้งหมด (ล่าสุดก่อน) พร้อมจำนวนธุรกรรมแต้มที่อ้างอิงแต่ละกติกา */
    public List<LoyaltyRuleView> list(CurrentUser user) {
        user.require(Role.ADMIN);
        return rules.findAll().stream()
                .sorted(Comparator.comparing(LoyaltyRule::createdAt).reversed())
                .map(this::toView)
                .toList();
    }

    /** กติกาที่เปิดใช้งานอยู่ (ใช้ภายในระบบ — ไม่ตรวจสิทธิ์) */
    public Optional<LoyaltyRule> activeRule() {
        return rules.findByStatus(LoyaltyRuleStatus.ACTIVE).stream()
                .max(Comparator.comparing(LoyaltyRule::createdAt));
    }

    public Optional<LoyaltyRule> findById(String ruleId) {
        return rules.findById(ruleId);
    }

    /** บันทึกกติกาใหม่ — ถ้าเปิดใช้งาน กติกาเดิมที่เปิดอยู่จะเป็น "สิ้นสุดแล้ว" */
    public synchronized List<LoyaltyRuleView> create(CurrentUser user, LoyaltyRuleRequest req) {
        user.require(Role.ADMIN);
        if (req.status() == LoyaltyRuleStatus.ENDED) {
            throw ApiException.badRequest("RULE_STATUS_INVALID", "สถานะของกติกาใหม่ต้องเป็น เปิดใช้งาน หรือ ปิดใช้งาน");
        }
        if (req.minRedeemPoints() > req.maxRedeemPoints()) {
            throw ApiException.badRequest("REDEEM_RANGE_INVALID", "แต้มขั้นต่ำที่ใช้ได้ต้องไม่มากกว่าแต้มสูงสุด");
        }
        if (req.status() == LoyaltyRuleStatus.ACTIVE) {
            rules.findByStatus(LoyaltyRuleStatus.ACTIVE)
                    .forEach(r -> rules.save(r.withStatus(LoyaltyRuleStatus.ENDED)));
        }
        rules.save(new LoyaltyRule(new ObjectId().toHexString(), req.spendingAmount(), req.pointsEarned(),
                Money.scale(req.pointValue()), req.minRedeemPoints(), req.maxRedeemPoints(), req.effectiveDate(),
                user.name(), req.status(), LocalDateTime.now(clock)));
        return list(user);
    }

    private LoyaltyRuleView toView(LoyaltyRule r) {
        List<PointTransaction> txs = transactions.findByRuleId(r.ruleId());
        long earn = txs.stream().filter(t -> t.transactionType() == TransactionType.EARN).count();
        return new LoyaltyRuleView(r, earn, txs.size() - earn);
    }
}
