package com.example.project.product;

import com.mongodb.client.result.UpdateResult;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ProductOrderService {
    private final ProductRepository products;
    private final ProductOrderRepository orders;
    private final MongoTemplate mongo;

    public ProductOrderService(ProductRepository products, ProductOrderRepository orders, MongoTemplate mongo) {
        this.products = products;
        this.orders = orders;
        this.mongo = mongo;
    }

    public ProductOrder create(ProductOrderRequest req) {
        List<ProductOrder.Line> lines = new ArrayList<>();
        try {
            for (ProductOrderRequest.Line l : req.items()) {
                Product p = products.findById(l.productId()).filter(Product::isActive)
                        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "ไม่พบสินค้าในรายการสั่งซื้อ"));
                // ตัดสต็อกแบบ atomic: สำเร็จเฉพาะเมื่อสต็อกพอ
                UpdateResult r = mongo.updateFirst(
                        new Query(Criteria.where("id").is(p.getId()).and("stock").gte(l.quantity())),
                        new Update().inc("stock", -l.quantity()), Product.class);
                if (r.getModifiedCount() == 0) {
                    throw new ResponseStatusException(HttpStatus.CONFLICT, "สินค้า “" + p.getName() + "” มีสต็อกไม่เพียงพอ");
                }
                lines.add(new ProductOrder.Line(p.getId(), p.getShopId(), p.getName(), p.getPrice(), l.quantity()));
            }
        } catch (RuntimeException e) {
            lines.forEach(this::restoreStock); // คืนสต็อกที่ตัดไปแล้ว
            throw e;
        }

        ProductOrder order = new ProductOrder();
        order.setUserId(StringUtils.hasText(req.userId()) ? req.userId() : null);
        order.setCustomerName(req.customerName().trim());
        order.setPhone(req.phone());
        order.setItems(lines);
        order.setTotal(lines.stream()
                .map(x -> x.getUnitPrice().multiply(BigDecimal.valueOf(x.getQuantity())))
                .reduce(BigDecimal.ZERO, BigDecimal::add));
        order.setCreatedAt(Instant.now());
        return orders.save(order);
    }

    public List<ProductOrder> list(String shopId, String userId) {
        return orders.findAll(Sort.by(Sort.Direction.DESC, "createdAt")).stream()
                .filter(o -> !StringUtils.hasText(userId) || userId.equals(o.getUserId()))
                .filter(o -> !StringUtils.hasText(shopId)
                        || o.getItems().stream().anyMatch(i -> shopId.equals(i.getShopId())))
                .toList();
    }

    /** ยกเลิกคำสั่งซื้อและคืนสต็อก (ยกเลิกซ้ำไม่ได้) */
    public ProductOrder cancel(String id) {
        ProductOrder o = orders.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "ไม่พบคำสั่งซื้อ"));
        if (o.getStatus() == ProductOrder.Status.CANCELLED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "คำสั่งซื้อนี้ถูกยกเลิกแล้ว");
        }
        o.getItems().forEach(this::restoreStock);
        o.setStatus(ProductOrder.Status.CANCELLED);
        o.setCancelledAt(Instant.now());
        return orders.save(o);
    }

    /** ให้ระบบชำระเงินเรียกเมื่อลูกค้าจ่ายแล้ว */
    public ProductOrder markPaid(String id) {
        ProductOrder o = orders.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "ไม่พบคำสั่งซื้อ"));
        if (o.getStatus() == ProductOrder.Status.CANCELLED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "คำสั่งซื้อนี้ถูกยกเลิกแล้ว");
        }
        o.setStatus(ProductOrder.Status.PAID);
        return orders.save(o);
    }

    private void restoreStock(ProductOrder.Line l) {
        mongo.updateFirst(new Query(Criteria.where("id").is(l.getProductId())),
                new Update().inc("stock", l.getQuantity()), Product.class);
    }
}
