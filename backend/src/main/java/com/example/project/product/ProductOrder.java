package com.example.project.product;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * คำสั่งซื้อสินค้าหน้าร้าน (collection product_orders — แยกจาก bookings ของทีมจองคิว)
 * ยังไม่มีระบบชำระเงิน: สั่งซื้อสำเร็จ = PLACED และนับเป็นรายได้สินค้า เมื่อมีระบบชำระเงินให้เปลี่ยนเป็น PAID ผ่าน markPaid
 */
@Document(collection = "product_orders")
public class ProductOrder {
    @Id
    private String id;
    @Indexed
    private String userId;          // อ้าง S1 User (ว่างได้ถ้ายังไม่ล็อกอิน)
    private String customerName;
    private String phone;
    private List<Line> items = new ArrayList<>();
    private BigDecimal total = BigDecimal.ZERO;
    private Status status = Status.PLACED;
    @Indexed
    private Instant createdAt;
    private Instant cancelledAt;

    public enum Status { PLACED, PAID, CANCELLED }

    /** 1 บรรทัดในคำสั่งซื้อ เก็บชื่อและราคา ณ วันที่ซื้อไว้ (แก้ราคาสินค้าทีหลังไม่กระทบประวัติ) */
    public static class Line {
        private String productId;
        private String shopId;
        private String name;
        private BigDecimal unitPrice;
        private int quantity;

        public Line() {}

        public Line(String productId, String shopId, String name, BigDecimal unitPrice, int quantity) {
            this.productId = productId;
            this.shopId = shopId;
            this.name = name;
            this.unitPrice = unitPrice;
            this.quantity = quantity;
        }

        public String getProductId() { return productId; }
        public void setProductId(String productId) { this.productId = productId; }
        public String getShopId() { return shopId; }
        public void setShopId(String shopId) { this.shopId = shopId; }
        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
        public BigDecimal getUnitPrice() { return unitPrice; }
        public void setUnitPrice(BigDecimal unitPrice) { this.unitPrice = unitPrice; }
        public int getQuantity() { return quantity; }
        public void setQuantity(int quantity) { this.quantity = quantity; }
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }
    public String getCustomerName() { return customerName; }
    public void setCustomerName(String customerName) { this.customerName = customerName; }
    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }
    public List<Line> getItems() { return items; }
    public void setItems(List<Line> items) { this.items = items; }
    public BigDecimal getTotal() { return total; }
    public void setTotal(BigDecimal total) { this.total = total; }
    public Status getStatus() { return status; }
    public void setStatus(Status status) { this.status = status; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    public Instant getCancelledAt() { return cancelledAt; }
    public void setCancelledAt(Instant cancelledAt) { this.cancelledAt = cancelledAt; }
}
