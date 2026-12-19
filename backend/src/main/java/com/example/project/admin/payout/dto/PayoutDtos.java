package com.example.project.admin.payout.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import com.example.project.external.shop.ShopInfo;
import com.example.project.payment.model.PaymentType;
import com.example.project.admin.payout.model.ShopPayout;
import com.example.project.admin.payout.model.PayoutStatus;
import com.example.project.admin.payout.model.PayoutItemStatus;
import com.example.project.admin.payout.model.PayoutItem;


public final class PayoutDtos {
    private PayoutDtos() {}

    // ---------- คำขอ ----------

    /** shopIds ไม่ส่ง = เตรียมทุกร้านที่มียอด */
    public record PrepareRequest(@NotNull LocalDate periodStart, @NotNull LocalDate periodEnd, List<String> shopIds) {}

    public record FailRequest(@NotBlank @Size(min = 5, max = 500) String reason) {}

    // ---------- รายการที่รอเตรียม ----------

    public record CandidatePayment(String paymentId, String bookingId, PaymentType paymentType, Instant confirmedAt,
                                   BigDecimal amount, BigDecimal feeAmount, BigDecimal netAmount) {}

    public record ShopCandidate(String shopId, String shopName, boolean bankAccountReady, int paymentCount,
                                BigDecimal grossAmount, BigDecimal feeAmount, BigDecimal netAmount, List<CandidatePayment> payments) {}

    public record CandidatesResponse(LocalDate periodStart, LocalDate periodEnd, String feePolicyId, BigDecimal feeRate,
                                     BigDecimal grossAmount, BigDecimal feeAmount, BigDecimal netAmount, List<ShopCandidate> shops) {}

    public record SkippedShop(String shopId, String reason) {}

    public record PrepareResponse(List<PayoutDetail> created, List<SkippedShop> skipped) {}

    // ---------- payout ----------

    public record BankAccount(String bankName, String accountNo, String accountMasked, String accountName) {
        /** เลขบัญชีเต็มให้คนที่โอนเงินได้ (ADMIN / OWNER) เห็นเท่านั้น */
        public static BankAccount of(ShopPayout o, boolean full) {
            String masked = new ShopInfo(o.getShopId(), o.getShopName(), o.getBankName(), o.getAccountNo(), o.getAccountName()).accountMasked();
            return new BankAccount(o.getBankName(), full ? o.getAccountNo() : null, masked, o.getAccountName());
        }
    }

    public record PayoutRow(String payoutId, String shopId, String shopName, LocalDate periodStart, LocalDate periodEnd,
                            int itemCount, BigDecimal grossAmount, BigDecimal feeRateSnapshot, BigDecimal feeAmount, BigDecimal netAmount,
                            PayoutStatus status, String transferReference, LocalDateTime paidAt, String failureReason,
                            Instant createdAt, Instant updatedAt) {
        public static PayoutRow of(ShopPayout o) {
            return new PayoutRow(o.getPayoutId(), o.getShopId(), o.getShopName(), o.getPeriodStart(), o.getPeriodEnd(),
                o.getItems().size(), o.getGrossAmount(), o.getFeeRateSnapshot(), o.getFeeAmount(), o.getNetAmount(),
                o.getStatus(), o.getTransferReference(), o.getPaidAt(), o.getFailureReason(), o.getCreatedAt(), o.getUpdatedAt());
        }
    }

    public record PayoutItemResponse(String payoutItemId, String paymentId, String bookingId, PaymentType paymentType,
                                     Instant confirmedAt, BigDecimal amountIncluded, BigDecimal feeAmount, BigDecimal netAmount,
                                     PayoutItemStatus status) {
       public static PayoutItemResponse of(PayoutItem i) {
            return new PayoutItemResponse(i.getPayoutItemId(), i.getPaymentId(), i.getBookingId(), i.getPaymentType(),
                i.getConfirmedAt(), i.getAmountIncluded(), i.getFeeAmount(), i.getNetAmount(), i.getStatus());
        }
    }

    public record PayoutDetail(PayoutRow summary, String scheduleId, String feePolicyId, BankAccount bankAccount,
                               String transferProofUrl, String transferProofContentType, String transferNote,
                               String preparedBy, String processedBy, boolean canRecordTransfer, boolean canMarkFailed,
                               List<PayoutItemResponse> items) {
       public static PayoutDetail of(ShopPayout o, boolean processor) {
            boolean open = o.getStatus() != PayoutStatus.PAID;
            return new PayoutDetail(PayoutRow.of(o), o.getScheduleId(), o.getFeePolicyId(), BankAccount.of(o, processor),
                o.getTransferProofUrl(), o.getTransferProofContentType(), o.getTransferNote(), o.getPreparedBy(), o.getProcessedBy(),
                processor && open, processor && o.getStatus() == PayoutStatus.PREPARED,
                o.getItems().stream().map(PayoutItemResponse::of).toList());
        }
    }

    public record PayoutStats(long prepared, long failed, BigDecimal awaitingTransferAmount, long paidThisMonth,
                              BigDecimal paidThisMonthAmount) {}
}
