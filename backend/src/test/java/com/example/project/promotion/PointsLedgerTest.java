package com.example.project.promotion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.example.project.promotion.model.LoyaltyAccount;
import com.example.project.promotion.model.PointTransaction;
import com.example.project.promotion.model.TransactionType;
import com.example.project.promotion.repository.LoyaltyAccountRepository;
import com.example.project.promotion.repository.PointTransactionRepository;
import com.example.project.promotion.service.PointsLedger;

/** S6 Loyalty Points — บันทึกการได้ ใช้ และคืนแต้มของลูกค้า (กันได้แต้มซ้ำ, หักแต้มเมื่อแลก) */
class PointsLedgerTest {
    private LoyaltyAccountRepository accounts;
    private PointTransactionRepository transactions;
    private PointsLedger ledger;

    @BeforeEach
    void setUp() {
        accounts = mock(LoyaltyAccountRepository.class);
        transactions = mock(PointTransactionRepository.class);
        Clock clock = Clock.fixed(Instant.parse("2026-12-19T03:00:00Z"), ZoneId.of("Asia/Bangkok"));
        ledger = new PointsLedger(accounts, transactions, clock);
    }

    /** ลูกค้า CUS-001 มีบัญชีแต้มอยู่แล้ว ยอดคงเหลือตามที่กำหนด */
    private void balanceIs(int points) {
        when(accounts.findByCustomerId("CUS-001"))
                .thenReturn(Optional.of(new LoyaltyAccount("ACC-1", points, null, null, "CUS-001")));
    }

    /** การจอง B1 เคยมีรายการแต้มประเภทนี้แล้ว */
    private void bookingHas(TransactionType type, int points) {
        when(transactions.findByBookingIdAndTransactionType("B1", type))
                .thenReturn(Optional.of(new PointTransaction("T-" + type, points, type, null, "ACC-1", "B1", "R1")));
    }

    // การจองนี้เคยได้แต้มแล้ว (เช่น ได้รับแจ้งการชำระซ้ำ) → ไม่ให้แต้มซ้ำ และไม่บันทึกอะไรเพิ่ม
    @Test
    void doesNotEarnTwiceForSameBooking() {
        bookingHas(TransactionType.EARN, 6);

        boolean earned = ledger.earn("CUS-001", "B1", 6, "R1");

        assertThat(earned).isFalse();
        verify(transactions, never()).save(any());
        verify(accounts, never()).save(any());
    }

    // ได้แต้มครั้งแรกของการจองนี้ บัญชีมี 10 แต้ม ได้เพิ่ม 6 → ยอดใหม่ 16 และบันทึกรายการ EARN +6
    @Test
    void firstEarnAddsPointsToBalance() {
        balanceIs(10);

        boolean earned = ledger.earn("CUS-001", "B1", 6, "R1");

        assertThat(earned).isTrue();
        verify(transactions).save(argThat((PointTransaction t) ->
                t.points() == 6 && t.transactionType() == TransactionType.EARN && "B1".equals(t.bookingId())));
        verify(accounts).save(argThat((LoyaltyAccount a) -> a.pointsBalance() == 16));
    }

    // แลกแต้ม บัญชีมี 200 แต้ม ใช้ 100 → ยอดใหม่ 100 และบันทึกรายการ REDEEM −100
    @Test
    void redeemDeductsPoints() {
        balanceIs(200);

        ledger.redeem("CUS-001", "B1", 100, "R1");

        verify(transactions).save(argThat((PointTransaction t) ->
                t.points() == -100 && t.transactionType() == TransactionType.REDEEM));
        verify(accounts).save(argThat((LoyaltyAccount a) -> a.pointsBalance() == 100));
    }

    // ลูกค้าใหม่ที่ยังไม่มีบัญชีแต้ม → สร้างบัญชียอด 0 ให้ก่อน แล้วเพิ่มเป็น 6
    @Test
    void newCustomerGetsAccountCreatedOnFirstEarn() {
        when(accounts.save(any(LoyaltyAccount.class))).thenAnswer(inv -> inv.getArgument(0));

        boolean earned = ledger.earn("CUS-001", "B1", 6, "R1");

        assertThat(earned).isTrue();
        verify(accounts).save(argThat((LoyaltyAccount a) -> a.pointsBalance() == 0 && "CUS-001".equals(a.customerId())));
        verify(accounts).save(argThat((LoyaltyAccount a) -> a.pointsBalance() == 6));
    }

    // จำนวนแต้มเป็น 0 → ไม่ได้แต้มและไม่หักแต้ม ไม่แตะบัญชีหรือรายการเลย
    @Test
    void zeroPointsAreIgnored() {
        assertThat(ledger.earn("CUS-001", "B1", 0, "R1")).isFalse();
        ledger.redeem("CUS-001", "B1", 0, "R1");

        verifyNoInteractions(accounts);
        verifyNoInteractions(transactions);
    }

    // การจองถูกยกเลิก แต่เคยคืนแต้มที่ใช้ไปแล้ว → ไม่คืนซ้ำ (คืน 0 แต้ม)
    @Test
    void refundsRedeemedPointsOnlyOnce() {
        bookingHas(TransactionType.REDEEM, -100);
        bookingHas(TransactionType.REFUND, 100);

        int refunded = ledger.refundRedeem("CUS-001", "B1");

        assertThat(refunded).isEqualTo(0);
        verify(transactions, never()).save(any());
        verify(accounts, never()).save(any());
    }
}
