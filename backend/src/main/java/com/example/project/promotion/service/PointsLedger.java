package com.example.project.promotion.service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Optional;
import org.bson.types.ObjectId;
import org.springframework.stereotype.Service;
import com.example.project.promotion.model.LoyaltyAccount;
import com.example.project.promotion.model.PointTransaction;
import com.example.project.promotion.model.TransactionType;
import com.example.project.promotion.repository.LoyaltyAccountRepository;
import com.example.project.promotion.repository.PointTransactionRepository;

/**
 * บัญชีแต้มของลูกค้า — ที่เดียวที่เปลี่ยนยอดแต้ม (ทุกครั้งคู่กับ PointTransaction ยอดคงเหลือจึงเท่ากับผลรวมธุรกรรมเสมอ)
 * ต่อการจองมี REDEEM ได้ 1 รายการ (เปลี่ยนได้ก่อนส่งสลิป), EARN ได้ 1 รายการ (ให้ครั้งเดียวเมื่อชำระครบ)
 * และ REFUND ได้ 1 รายการ (คืนแต้มที่ใช้ เมื่อการจองถูกยกเลิก — REDEEM เดิมเก็บไว้เป็นประวัติ)
 */
@Service
public class PointsLedger {
    private final LoyaltyAccountRepository accounts;
    private final PointTransactionRepository transactions;
    private final Clock clock;

    public PointsLedger(LoyaltyAccountRepository accounts, PointTransactionRepository transactions, Clock clock) {
        this.accounts = accounts;
        this.transactions = transactions;
        this.clock = clock;
    }

    public int balance(String customerId) {
        return accounts.findByCustomerId(customerId).map(LoyaltyAccount::pointsBalance).orElse(0);
    }

    public Optional<String> accountId(String customerId) {
        return accounts.findByCustomerId(customerId).map(LoyaltyAccount::loyaltyAccountId);
    }

    /** ธุรกรรม REDEEM ของการจองนี้ (ว่าง = ไม่ได้ใช้แต้ม) */
    public Optional<PointTransaction> redeemOf(String bookingId) {
        return transactions.findByBookingIdAndTransactionType(bookingId, TransactionType.REDEEM);
    }

    public Optional<PointTransaction> earnOf(String bookingId) {
        return transactions.findByBookingIdAndTransactionType(bookingId, TransactionType.EARN);
    }

    /** คืนแต้มที่ใช้กับการจองนี้ (ลบ REDEEM เดิม) — ใช้ตอนลูกค้าเปลี่ยนจำนวนแต้มก่อนส่งสลิป */
    public synchronized void releaseRedeem(String customerId, String bookingId) {
        redeemOf(bookingId).ifPresent(tx -> {
            transactions.deleteById(tx.pointTransactionId());
            adjust(customerId, -tx.points());
        });
    }

    public Optional<PointTransaction> refundOf(String bookingId) {
        return transactions.findByBookingIdAndTransactionType(bookingId, TransactionType.REFUND);
    }

    /**
     * การจองถูกยกเลิก → คืนแต้มที่ใช้กับการจองนี้เข้าบัญชี (บันทึกเป็น REFUND) คืนให้ครั้งเดียว
     *
     * @return จำนวนแต้มที่คืน (0 = ไม่ได้ใช้แต้ม หรือคืนไปแล้ว)
     */
    public synchronized int refundRedeem(String customerId, String bookingId) {
        Optional<PointTransaction> redeem = redeemOf(bookingId);
        if (redeem.isEmpty() || refundOf(bookingId).isPresent()) return 0;
        int points = -redeem.get().points();
        add(customerId, bookingId, points, TransactionType.REFUND, redeem.get().ruleId());
        return points;
    }

    public synchronized void redeem(String customerId, String bookingId, int points, String ruleId) {
        if (points <= 0) return;
        add(customerId, bookingId, -points, TransactionType.REDEEM, ruleId);
    }

    /** ให้แต้มของการจอง — ให้ไปแล้วจะไม่ให้ซ้ำ (คืน false) */
    public synchronized boolean earn(String customerId, String bookingId, int points, String ruleId) {
        if (points <= 0 || earnOf(bookingId).isPresent()) return false;
        add(customerId, bookingId, points, TransactionType.EARN, ruleId);
        return true;
    }

    private void add(String customerId, String bookingId, int points, TransactionType type, String ruleId) {
        LoyaltyAccount account = account(customerId);
        transactions.save(new PointTransaction(new ObjectId().toHexString(), points, type,
                LocalDateTime.now(clock), account.loyaltyAccountId(), bookingId, ruleId));
        accounts.save(account.withBalance(account.pointsBalance() + points, LocalDateTime.now(clock)));
    }

    private void adjust(String customerId, int delta) {
        LoyaltyAccount account = account(customerId);
        accounts.save(account.withBalance(account.pointsBalance() + delta, LocalDateTime.now(clock)));
    }

    /** บัญชีของลูกค้า (ยังไม่มี = สร้างใหม่ยอด 0) */
    LoyaltyAccount account(String customerId) {
        return accounts.findByCustomerId(customerId).orElseGet(() -> {
            LocalDateTime now = LocalDateTime.now(clock);
            return accounts.save(new LoyaltyAccount(new ObjectId().toHexString(), 0, now, now, customerId));
        });
    }
}
