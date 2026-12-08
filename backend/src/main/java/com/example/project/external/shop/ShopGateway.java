package com.example.project.external.shop;

import java.util.Optional;

/**
 * จุดเชื่อมกับระบบ Shop (S9) ของเพื่อน
 * ตอนนี้ใช้ MockShopGateway — เมื่อ S9 มีข้อมูลบัญชีธนาคารแล้ว ให้ทำ implementation ใหม่แล้วปิด Mock
 */
public interface ShopGateway {
    Optional<ShopInfo> findById(String shopId);
}
