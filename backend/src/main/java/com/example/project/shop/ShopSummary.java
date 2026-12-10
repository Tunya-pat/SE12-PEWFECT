package com.example.project.shop;

import java.math.BigDecimal;

/**
 * ข้อมูลร้านสำหรับหน้า "ร้านค้าทั้งหมด" ของลูกค้า: ข้อมูลร้าน + สรุปบริการ ห้อง และสินค้าที่เปิดขาย
 * (รวมมาให้ในคำขอเดียว หน้าเว็บจึงไม่ต้องยิง API ทีละร้าน)
 */
public record ShopSummary(
        String id,
        String name,
        String description,
        String address,
        String phone,
        String openingHours,
        Shop.Status status,
        String imageUrl,
        int serviceCount,
        int roomTypeCount,
        long productCount,
        BigDecimal minServicePrice,
        BigDecimal minRoomPrice) {}
