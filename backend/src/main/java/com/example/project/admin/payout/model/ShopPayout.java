package com.example.project.admin.payout.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Version;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;
import com.example.project.common.ApiException;
import com.example.project.external.shop.ShopInfo;
import com.example.project.admin.payout.service.*;

/**
 * รอบจ่ายเงินให้ร้าน 1 ร้าน 1 ช่วงเวลา (S5)
 * ยอดเงิน, อัตราค่าธรรมเนียม และบัญชีปลายทาง ถูก "ถ่ายสำเนา" ไว้ตอนเตรียม — นโยบาย/บัญชีเปลี่ยนทีหลังก็ไม่กระทบรอบเก่า
 */
@Document(collection = "shop_payouts")
public class ShopPayout {
    @Id
    private String payoutId;
    @Version
    private Long version;

    private String shopId;
    private String scheduleId;
    private String feePolicyId;
    private LocalDate periodStart;
    private LocalDate periodEnd;

    @Field(targetType = FieldType.DECIMAL128)
    private BigDecimal grossAmount;
    @Field(targetType = FieldType.DECIMAL128)
    private BigDecimal feeRateSnapshot;
    @Field(targetType = FieldType.DECIMAL128)
    private BigDecimal feeAmount;
    @Field(targetType = FieldType.DECIMAL128)
    private BigDecimal netAmount;

    /** บัญชีปลายทาง ณ ตอนเตรียม (มาจาก S9) */
    private String shopName;
    private String bankName;
    private String accountNo;
    private String accountName;

    private PayoutStatus status;
    private String transferReference;
    private String transferProofUrl;
    private String transferProofFileId;
    private String transferProofContentType;
    private LocalDateTime paidAt;
    private String transferNote;
    private String failureReason;

    private String preparedBy;
    private String processedBy;
    private List<PayoutItem> items = new ArrayList<>();
    private Instant createdAt;
    private Instant updatedAt;

    public ShopPayout() {}

    public static ShopPayout prepare(String payoutId, ShopInfo shop, String scheduleId, String feePolicyId, BigDecimal feeRate,
                              LocalDate periodStart, LocalDate periodEnd, List<PayoutItem> items, String by, Instant now) {
        if (items.isEmpty()) throw new IllegalArgumentException("payout ต้องมีอย่างน้อย 1 รายการ");
        ShopPayout o = new ShopPayout();
        o.payoutId = payoutId;
        o.shopId = shop.shopId();
        o.shopName = shop.name();
        o.bankName = shop.bankName();
        o.accountNo = shop.accountNo();
        o.accountName = shop.accountName();
        o.scheduleId = scheduleId;
        o.feePolicyId = feePolicyId;
        o.feeRateSnapshot = feeRate;
        o.periodStart = periodStart;
        o.periodEnd = periodEnd;
        o.items = new ArrayList<>(items);
        o.grossAmount = PayoutCalculator.money(items.stream().map(PayoutItem::getAmountIncluded).reduce(BigDecimal.ZERO, BigDecimal::add));
        o.feeAmount = PayoutCalculator.money(items.stream().map(PayoutItem::getFeeAmount).reduce(BigDecimal.ZERO, BigDecimal::add));
        o.netAmount = o.grossAmount.subtract(o.feeAmount);
        o.status = PayoutStatus.PREPARED;
        o.preparedBy = by;
        o.createdAt = now;
        o.updatedAt = now;
        return o;
    }

    /** บันทึกว่าโอนแล้ว: ได้จากรอบที่เตรียมไว้ หรือรอบที่โอนไม่สำเร็จ (โอนใหม่) */
    public void recordTransfer(LocalDateTime paidAt, String reference, String proofUrl, String proofFileId, String proofContentType,
                        String note, String by, Instant now) {
        if (status == PayoutStatus.PAID) throw ApiException.conflict("PAYOUT_ALREADY_PAID", "รอบนี้บันทึกการโอนไปแล้ว");
        this.status = PayoutStatus.PAID;
        this.paidAt = paidAt;
        this.transferReference = reference;
        this.transferProofUrl = proofUrl;
        this.transferProofFileId = proofFileId;
        this.transferProofContentType = proofContentType;
        this.transferNote = note;
        this.failureReason = null;
        this.processedBy = by;
        this.updatedAt = now;
        items.forEach(i -> i.setStatus(PayoutItemStatus.PAID));
    }

    /** โอนไม่สำเร็จ (เช่น บัญชีปลายทางถูกปิด) — ได้เฉพาะรอบที่ยังไม่ได้โอน */
    public void markFailed(String reason, String by, Instant now) {
        if (status != PayoutStatus.PREPARED) {
            throw ApiException.conflict("PAYOUT_NOT_PREPARED", "แจ้งโอนไม่สำเร็จได้เฉพาะรอบที่สถานะ PREPARED");
        }
        this.status = PayoutStatus.FAILED;
        this.failureReason = reason;
        this.processedBy = by;
        this.updatedAt = now;
        items.forEach(i -> i.setStatus(PayoutItemStatus.FAILED));
    }

    public String getPayoutId() { return payoutId; }
    public Long getVersion() { return version; }
    public String getShopId() { return shopId; }
    public String getScheduleId() { return scheduleId; }
    public String getFeePolicyId() { return feePolicyId; }
    public LocalDate getPeriodStart() { return periodStart; }
    public LocalDate getPeriodEnd() { return periodEnd; }
    public BigDecimal getGrossAmount() { return grossAmount; }
    public BigDecimal getFeeRateSnapshot() { return feeRateSnapshot; }
    public BigDecimal getFeeAmount() { return feeAmount; }
    public BigDecimal getNetAmount() { return netAmount; }
    public String getShopName() { return shopName; }
    public String getBankName() { return bankName; }
    public String getAccountNo() { return accountNo; }
    public String getAccountName() { return accountName; }
    public PayoutStatus getStatus() { return status; }
    public String getTransferReference() { return transferReference; }
    public String getTransferProofUrl() { return transferProofUrl; }
    public String getTransferProofFileId() { return transferProofFileId; }
    public String getTransferProofContentType() { return transferProofContentType; }
    public LocalDateTime getPaidAt() { return paidAt; }
    public String getTransferNote() { return transferNote; }
    public String getFailureReason() { return failureReason; }
    public String getPreparedBy() { return preparedBy; }
    public String getProcessedBy() { return processedBy; }
    public List<PayoutItem> getItems() { return items; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
