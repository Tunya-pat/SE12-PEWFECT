package com.example.project.product;

import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/product-orders")
public class ProductOrderController {
    private final ProductOrderService service;

    public ProductOrderController(ProductOrderService service) { this.service = service; }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ProductOrder create(@Valid @RequestBody ProductOrderRequest request) { return service.create(request); }

    @GetMapping
    public List<ProductOrder> list(@RequestParam(required = false) String shopId,
                                   @RequestParam(required = false) String userId) {
        return service.list(shopId, userId);
    }

    @PostMapping("/{id}/cancel")
    public ProductOrder cancel(@PathVariable String id) { return service.cancel(id); }

    /** จุดเชื่อมระบบชำระเงิน: เรียกเมื่อชำระเงินสำเร็จ */
    @PostMapping("/{id}/paid")
    public ProductOrder paid(@PathVariable String id) { return service.markPaid(id); }
}
