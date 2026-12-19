package com.example.project.external.catalog;

import java.util.List;

/** ร้านค้าและบริการที่ร้านเปิดให้บริการ */
public record CatalogShop(String shopId, String shopName, List<CatalogService> services) {
    public List<String> serviceIds() {
        return services.stream().map(CatalogService::serviceId).toList();
    }
}
