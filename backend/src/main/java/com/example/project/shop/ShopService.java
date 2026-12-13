package com.example.project.shop;

import com.example.project.account.model.User;
import com.example.project.account.service.AccountAccess;
import com.example.project.admin.platform.repository.PlatformSettingRepository;
import com.example.project.admin.verification.repository.ShopVerificationRepository;
import com.example.project.product.ProductRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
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
    private final ShopVerificationRepository verifications;
    private final PlatformSettingRepository settings;
    private final MongoTemplate mongo;

    public ShopService(ShopRepository shops, ServiceOfferingRepository offerings, RoomTypeRepository roomTypes,
                       ProductRepository products, BookingReadAdapter bookings,
                       ShopVerificationRepository verifications, PlatformSettingRepository settings, MongoTemplate mongo) {
        this.shops = shops;
        this.offerings = offerings;
        this.roomTypes = roomTypes;
        this.products = products;
        this.bookings = bookings;
        this.verifications = verifications;
        this.settings = settings;
        this.mongo = mongo;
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

    public Optional<Shop> findOwnedShop(String ownerId) {
        return shops.findById(ownerId)
                .filter(shop -> !StringUtils.hasText(shop.getOwnerId()) || ownerId.equals(shop.getOwnerId()))
                .or(() -> shops.findFirstByOwnerIdOrderByCreatedAtAscIdAsc(ownerId));
    }

    public Shop create(User owner, Shop in) {
        if (!AccountAccess.role(owner).equals("shop")) throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        String ownerId = owner.id();
        if (findOwnedShop(ownerId).isPresent()) throw shopAlreadyExists();

        // Both entry points insert with the account ID, so simultaneous creates cannot produce two shops.
        in.setId(ownerId);
        in.setOwnerId(ownerId);
        in.setCreatedAt(Instant.now());
        boolean verificationRequired = settings.findById("shopVerificationRequired")
                .map(setting -> Boolean.parseBoolean(setting.settingValue())).orElse(true);
        boolean approved = verifications.findById(ownerId)
                .filter(verification -> "APPROVED".equals(verification.status())).isPresent();
        if ((verificationRequired && !approved) || in.getStatus() == Shop.Status.CLOSED) {
            in.setStatus(Shop.Status.CLOSED);
        } else {
            in.setStatus(Shop.Status.OPEN);
        }
        try {
            return shops.insert(in);
        } catch (DuplicateKeyException ex) {
            throw shopAlreadyExists();
        }
    }

    private ResponseStatusException shopAlreadyExists() {
        return new ResponseStatusException(HttpStatus.CONFLICT, "หนึ่งบัญชีร้านค้าสร้างได้หนึ่งร้าน กรุณาแก้ไขร้านเดิม");
    }

    private Shop requireManagedShop(User user, String id) {
        String role = AccountAccess.role(user);
        if (role.equals("admin")) return get(id);
        if (role.equals("shop")) {
            return findOwnedShop(user.id()).filter(shop -> shop.getId().equals(id))
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "แก้ไขได้เฉพาะร้านของบัญชีนี้"));
        }
        throw new ResponseStatusException(HttpStatus.FORBIDDEN);
    }

    public Shop update(User user, String id, Shop in) {
        Shop cur = requireManagedShop(user, id);
        cur.setName(in.getName());
        cur.setDescription(in.getDescription());
        cur.setAddress(in.getAddress());
        cur.setPhone(in.getPhone());
        cur.setOpeningHours(in.getOpeningHours());
        cur.setImageUrl(in.getImageUrl());
        if (in.getStatus() != null) cur.setStatus(in.getStatus());
        return replaceExisting(cur);
    }

    public Shop replaceExisting(Shop shop) {
        // Update only an existing record so an edit cannot restore a shop that was deleted concurrently.
        Update values = new Update().set("ownerId", shop.getOwnerId()).set("name", shop.getName())
                .set("description", shop.getDescription()).set("address", shop.getAddress())
                .set("phone", shop.getPhone()).set("openingHours", shop.getOpeningHours())
                .set("imageUrl", shop.getImageUrl()).set("status", shop.getStatus()).set("createdAt", shop.getCreatedAt());
        Shop saved = mongo.findAndModify(Query.query(Criteria.where("_id").is(shop.getId())), values,
                FindAndModifyOptions.options().returnNew(true), Shop.class);
        if (saved == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "ไม่พบร้านค้า");
        return saved;
    }

    /**
     * ลบร้านพร้อมสินค้า บริการ และประเภทห้องของร้าน
     * ถ้ายังมีใบจองที่ไม่จบ (รอยืนยัน/ยืนยันแล้ว/กำลังบริการ) จะไม่ให้ลบ เพราะลูกค้ายังรอรับบริการอยู่ ให้ปิดร้านชั่วคราวแทน
     */
    public void delete(User user, String id) {
        requireManagedShop(user, id);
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
