package com.example.project.product;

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

@RestController
@RequestMapping("/api/products")
public class ProductController {
    private final ProductService service;

    public ProductController(ProductService service) { this.service = service; }

    /** หน้าร้านเห็นเฉพาะสินค้าที่เปิดขาย ส่วนหน้าจัดการส่ง includeInactive=true */
    @GetMapping
    public List<Product> search(@RequestParam(required = false) String shopId,
                                @RequestParam(required = false) Product.Category category,
                                @RequestParam(required = false) Product.PetType petType,
                                @RequestParam(required = false) String q,
                                @RequestParam(defaultValue = "false") boolean includeInactive) {
        return service.search(shopId, category, petType, q, includeInactive);
    }

    @GetMapping("/{id}")
    public Product get(@PathVariable String id) { return service.get(id); }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Product create(@Valid @RequestBody Product product) { return service.create(product); }

    @PutMapping("/{id}")
    public Product update(@PathVariable String id, @Valid @RequestBody Product product) { return service.update(id, product); }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable String id) { service.delete(id); }
}
