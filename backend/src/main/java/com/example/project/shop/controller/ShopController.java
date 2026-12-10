package com.example.project.shop.controller;

import com.example.project.shop.model.Shop;
import com.example.project.shop.repository.ShopRepository;
import java.util.List;
import org.springframework.data.domain.Sort;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController("s9ShopController")
@RequestMapping("/api/s9/shops")
public class ShopController {
    private final ShopRepository shops;

    public ShopController(ShopRepository shops) {
        this.shops = shops;
    }

    @GetMapping
    public List<Shop> shops() {
        return shops.findAll(Sort.by("name", "id"));
    }
}
