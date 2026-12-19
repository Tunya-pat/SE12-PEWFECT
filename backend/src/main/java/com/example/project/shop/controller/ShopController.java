package com.example.project.shop.controller;

import com.example.project.shop.ShopRepository;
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
    public List<ShopResponse> shops() {
        return shops.findAll(Sort.by("name", "id")).stream()
                .map(shop -> new ShopResponse(shop.getId(), shop.getName(), shop.getAddress(), shop.getCategory(),
                        shop.getMaxQueue() == null ? 0 : shop.getMaxQueue(), shop.getOpenTime(), shop.getEndTime()))
                .toList();
    }

    public record ShopResponse(String id, String name, String location, String category, int maxQueue,
                               String openTime, String endTime) {}
}
