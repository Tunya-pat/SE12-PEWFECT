package com.example.project.mock;

import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Component;
import com.example.project.external.shop.ShopGateway;
import com.example.project.external.shop.ShopInfo;

/** ⚠️ MOCK — แทนระบบ Shop (S9) ชั่วคราว (ตรงกับ mock ใน frontend) */
@Component
public class MockShopGateway implements ShopGateway {
    private static final Map<String, ShopInfo> SHOPS = Map.of(
        "SHP-01", new ShopInfo("SHP-01", "Pawfect สุขุมวิท 39", "ธ.กสิกรไทย", "0123457890", "บจก. พอว์เฟคท์ สุขุมวิท"),
        "SHP-02", new ShopInfo("SHP-02", "Paws & Claws อารีย์", "ธ.ไทยพาณิชย์", "4061203312", "หจก. พอวส์ แอนด์ คลอวส์"),
        "SHP-03", new ShopInfo("SHP-03", "Meow Villa ทองหล่อ", "ธ.กรุงเทพ", "1500275509", "บจก. เมี้ยว วิลล่า"),
        "SHP-04", new ShopInfo("SHP-04", "Happy Tail เชียงใหม่", "ธ.กรุงไทย", "6620132204", "ร้านแฮปปี้เทล")
    );

    @Override
    public Optional<ShopInfo> findById(String shopId) {
        return Optional.ofNullable(SHOPS.get(shopId));
    }
}
