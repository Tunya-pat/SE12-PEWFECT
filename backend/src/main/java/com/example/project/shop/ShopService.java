package com.example.project.shop;

import com.example.project.product.ProductRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ShopService {
    private final ShopRepository shops;
    private final ServiceOfferingRepository offerings;
    private final RoomTypeRepository roomTypes;
    private final ProductRepository products;
    private final BookingReadAdapter bookings;

    public ShopService(ShopRepository shops, ServiceOfferingRepository offerings, RoomTypeRepository roomTypes,
                       ProductRepository products, BookingReadAdapter bookings) {
        this.shops = shops;
        this.offerings = offerings;
        this.roomTypes = roomTypes;
        this.products = products;
        this.bookings = bookings;
    }

    public List<Shop> list(String q, Shop.Status status) {
        String needle = StringUtils.hasText(q) ? q.trim().toLowerCase() : null;
        return shops.findAll(Sort.by(Sort.Direction.DESC, "createdAt")).stream()
                .filter(s -> status == null || s.getStatus() == status)
                .filter(s -> needle == null
                        || (s.getName() != null && s.getName().toLowerCase().contains(needle))
                        || (s.getAddress() != null && s.getAddress().toLowerCase().contains(needle)))
                .toList();
    }

    /** รายการร้านสำหรับลูกค้า: ร้านที่เปิดอยู่ขึ้นก่อน แล้วเรียงตามชื่อ พร้อมสรุปบริการ ห้อง สินค้า */
    public List<ShopSummary> directory(String q, Shop.Status status) {
        return list(q, status).stream()
                .sorted(Comparator.comparing((Shop s) -> s.getStatus() == Shop.Status.OPEN ? 0 : 1)
                        .thenComparing(s -> s.getName() == null ? "" : s.getName().toLowerCase()))
                .map(this::summarize)
                .toList();
    }

    private ShopSummary summarize(Shop s) {
        List<ServiceOffering> services = offerings.findByShopId(s.getId()).stream().filter(ServiceOffering::isActive).toList();
        List<RoomType> rooms = roomTypes.findByShopId(s.getId()).stream().filter(RoomType::isActive).toList();
        BigDecimal minService = services.stream().map(ServiceOffering::getPrice).filter(Objects::nonNull)
                .min(Comparator.naturalOrder()).orElse(null);
        BigDecimal minRoom = rooms.stream().map(RoomType::getPricePerNight).filter(Objects::nonNull)
                .min(Comparator.naturalOrder()).orElse(null);
        return new ShopSummary(s.getId(), s.getName(), s.getDescription(), s.getAddress(), s.getPhone(),
                s.getOpeningHours(), s.getStatus(), s.getImageUrl(), services.size(), rooms.size(),
                products.countByShopIdAndActive(s.getId(), true), minService, minRoom);
    }

    public Shop get(String id) {
        return shops.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "ไม่พบร้านค้า"));
    }

    public Shop create(Shop in) {
        in.setId(null);
        in.setCreatedAt(Instant.now());
        if (in.getStatus() == null) in.setStatus(Shop.Status.OPEN);
        return shops.save(in);
    }

    public Shop update(String id, Shop in) {
        Shop cur = get(id);
        cur.setName(in.getName());
        cur.setDescription(in.getDescription());
        cur.setAddress(in.getAddress());
        cur.setPhone(in.getPhone());
        cur.setOpeningHours(in.getOpeningHours());
        cur.setImageUrl(in.getImageUrl());
        if (in.getStatus() != null) cur.setStatus(in.getStatus());
        return shops.save(cur);
    }

    /**
     * ลบร้านพร้อมสินค้า บริการ และประเภทห้องของร้าน
     * ถ้ายังมีใบจองที่ไม่จบ (รอยืนยัน/ยืนยันแล้ว/กำลังบริการ) จะไม่ให้ลบ เพราะลูกค้ายังรอรับบริการอยู่ ให้ปิดร้านชั่วคราวแทน
     */
    public void delete(String id) {
        get(id);
        long active = bookings.countActiveByShop(id);
        if (active > 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "ลบร้านไม่ได้ ยังมีการจองที่ไม่จบ " + active + " รายการ ให้เปลี่ยนสถานะร้านเป็น “ปิดชั่วคราว” แทน");
        }
        products.deleteByShopId(id);
        offerings.deleteByShopId(id);
        roomTypes.deleteByShopId(id);
        shops.deleteById(id);
    }
}
