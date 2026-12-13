package com.example.project.shop;

import com.example.project.external.shop.ShopGateway;
import com.example.project.external.shop.ShopInfo;
import com.example.project.mock.MockShopGateway;
import java.util.Optional;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

@Primary
@Component
public class ShopPaymentGateway implements ShopGateway {
    private final ShopRepository shops;
    private final MockShopGateway demo;

    public ShopPaymentGateway(ShopRepository shops, MockShopGateway demo) {
        this.shops = shops;
        this.demo = demo;
    }

    @Override
    public Optional<ShopInfo> findById(String id) {
        return shops.findById(id).map(shop -> new ShopInfo(shop.getId(), shop.getName(), null, null, null))
                .or(() -> demo.findById(id));
    }
}
