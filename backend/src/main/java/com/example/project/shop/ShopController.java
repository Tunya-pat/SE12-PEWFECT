package com.example.project.shop;

import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** S9 ระบบจัดการร้านค้า: ร้านค้า (CRUD) */
@RestController
@RequestMapping("/api/shops")
public class ShopController {
    private final ShopService service;

    public ShopController(ShopService service) { this.service = service; }

    @GetMapping
    public List<Shop> list(@RequestParam(required = false) String q,
                           @RequestParam(required = false) Shop.Status status) {
        return service.list(q, status);
    }

    /** หน้า "ร้านค้าทั้งหมด" ของลูกค้า (ต้องอยู่ก่อน /{id} ไม่งั้นถูกตีความ directory เป็น id) */
    @GetMapping("/directory")
    public List<ShopSummary> directory(@RequestParam(required = false) String q,
                                       @RequestParam(required = false) Shop.Status status) {
        return service.directory(q, status);
    }

    @GetMapping("/{id}")
    public Shop get(@PathVariable String id) { return service.get(id); }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Shop create(@Valid @RequestBody Shop shop) { return service.create(shop); }

    @PutMapping("/{id}")
    public Shop update(@PathVariable String id, @Valid @RequestBody Shop shop) { return service.update(id, shop); }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable String id) { service.delete(id); }
}
