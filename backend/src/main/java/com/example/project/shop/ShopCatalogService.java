package com.example.project.shop;

import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

/** S9 — บริการอาบน้ำ/ตัดขน และประเภทห้องฝากเลี้ยง ของแต่ละร้าน */
@Service
public class ShopCatalogService {
    private final ShopRepository shops;
    private final ServiceOfferingRepository offerings;
    private final RoomTypeRepository roomTypes;

    public ShopCatalogService(ShopRepository shops, ServiceOfferingRepository offerings, RoomTypeRepository roomTypes) {
        this.shops = shops;
        this.offerings = offerings;
        this.roomTypes = roomTypes;
    }

    private void requireShop(String shopId) {
        if (!shops.existsById(shopId)) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "ไม่พบร้านค้า");
    }

    // ---------- บริการอาบน้ำ/ตัดขน ----------
    public List<ServiceOffering> services(String shopId, boolean activeOnly) {
        requireShop(shopId);
        return offerings.findByShopId(shopId).stream().filter(s -> !activeOnly || s.isActive()).toList();
    }

    public ServiceOffering createService(String shopId, ServiceOffering in) {
        requireShop(shopId);
        in.setId(null);
        in.setShopId(shopId);
        return offerings.save(in);
    }

    public ServiceOffering updateService(String shopId, String id, ServiceOffering in) {
        ServiceOffering cur = offerings.findById(id).filter(s -> shopId.equals(s.getShopId()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "ไม่พบบริการนี้ในร้าน"));
        cur.setName(in.getName());
        cur.setDescription(in.getDescription());
        cur.setPrice(in.getPrice());
        cur.setDurationMinutes(in.getDurationMinutes());
        cur.setActive(in.isActive());
        return offerings.save(cur);
    }

    public void deleteService(String shopId, String id) {
        ServiceOffering cur = offerings.findById(id).filter(s -> shopId.equals(s.getShopId()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "ไม่พบบริการนี้ในร้าน"));
        offerings.delete(cur);
    }

    // ---------- ประเภทห้องฝากเลี้ยง ----------
    public List<RoomType> roomTypes(String shopId, boolean activeOnly) {
        requireShop(shopId);
        return roomTypes.findByShopId(shopId).stream().filter(r -> !activeOnly || r.isActive()).toList();
    }

    public RoomType createRoomType(String shopId, RoomType in) {
        requireShop(shopId);
        in.setId(null);
        in.setShopId(shopId);
        return roomTypes.save(in);
    }

    public RoomType updateRoomType(String shopId, String id, RoomType in) {
        RoomType cur = roomTypes.findById(id).filter(r -> shopId.equals(r.getShopId()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "ไม่พบประเภทห้องนี้ในร้าน"));
        cur.setName(in.getName());
        cur.setDescription(in.getDescription());
        cur.setPricePerNight(in.getPricePerNight());
        cur.setRoomCount(in.getRoomCount());
        cur.setActive(in.isActive());
        return roomTypes.save(cur);
    }

    public void deleteRoomType(String shopId, String id) {
        RoomType cur = roomTypes.findById(id).filter(r -> shopId.equals(r.getShopId()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "ไม่พบประเภทห้องนี้ในร้าน"));
        roomTypes.delete(cur);
    }
}
