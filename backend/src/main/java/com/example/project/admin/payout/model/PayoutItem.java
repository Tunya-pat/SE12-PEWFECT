package com.example.project.admin.payout.model;

import java.math.BigDecimal;
import java.time.Instant;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;
import com.example.project.payment.model.PaymentType;

/** งวดชำระ 1 รายการที่รวมอยู่ในรอบจ่ายเงินร้าน (ฝังอยู่ใน ShopPayout) — Payment หนึ่งรายการอยู่ได้ใน payout เดียว */
public class PayoutItem {
    private String payoutItemId;
    private String paymentId;
    /** สำเนาไว้แสดงผล ไม่ต้องไปอ่าน payments ซ้ำ */
    private String bookingId;
    private PaymentType paymentType;
    private Instant confirmedAt;
    @Field(targetType = FieldType.DECIMAL128)
    private BigDecimal amountIncluded;
    @Field(targetType = FieldType.DECIMAL128)
    private BigDecimal feeAmount;
    @Field(targetType = FieldType.DECIMAL128)
    private BigDecimal netAmount;
    private PayoutItemStatus status;

    public PayoutItem() {}

    public PayoutItem(String payoutItemId, String paymentId, String bookingId, PaymentType paymentType, Instant confirmedAt,
               BigDecimal amountIncluded, BigDecimal feeAmount) {
        this.payoutItemId = payoutItemId;
        this.paymentId = paymentId;
        this.bookingId = bookingId;
        this.paymentType = paymentType;
        this.confirmedAt = confirmedAt;
        this.amountIncluded = amountIncluded;
        this.feeAmount = feeAmount;
        this.netAmount = amountIncluded.subtract(feeAmount);
        this.status = PayoutItemStatus.INCLUDED;
    }

    void setStatus(PayoutItemStatus status) { this.status = status; }

    public String getPayoutItemId() { return payoutItemId; }
    public String getPaymentId() { return paymentId; }
    public String getBookingId() { return bookingId; }
    public PaymentType getPaymentType() { return paymentType; }
    public Instant getConfirmedAt() { return confirmedAt; }
    public BigDecimal getAmountIncluded() { return amountIncluded; }
    public BigDecimal getFeeAmount() { return feeAmount; }
    public BigDecimal getNetAmount() { return netAmount; }
    public PayoutItemStatus getStatus() { return status; }
}
