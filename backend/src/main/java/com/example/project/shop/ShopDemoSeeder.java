package com.example.project.shop;

import com.example.project.product.Product;
import com.example.project.product.ProductOrder;
import com.example.project.product.ProductOrderRepository;
import com.example.project.product.ProductRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Random;
import org.bson.Document;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.stereotype.Component;

/**
 * S9 — ข้อมูลตัวอย่างของระบบจัดการร้านค้า/สินค้า ให้เปิดหน้าเว็บแล้วเห็นผลทันที
 *  - ร้าน shop1 + บริการ svc-bath/svc-cut + ห้อง room-std/room-vip ใช้ id เดียวกับข้อมูลจำลอง DEMO ของหน้าจอง
 *  - สินค้าและคำสั่งซื้อตัวอย่าง (เก็บใน collection ของระบบนี้เอง ไม่กระทบทีมอื่น)
 * ปิดได้ด้วย app.seed-shop-demo=false (ตัวแปรสภาพแวดล้อม APP_SEED_SHOP_DEMO=false)
 * app.seed-demo-revenue=true จะเพิ่มใบจองที่เสร็จแล้วลง bookings เพื่อให้กราฟรายได้บริการมีข้อมูล
 * ปิดไว้เป็นค่าเริ่มต้น เพราะใบจองจะไปโผล่ในหน้าติดตามสถานะของทีมอื่น
 */
@Component
@ConditionalOnProperty(name = "app.seed-shop-demo", havingValue = "true", matchIfMissing = true)
public class ShopDemoSeeder implements CommandLineRunner {
    private final ShopRepository shops;
    private final ServiceOfferingRepository offerings;
    private final RoomTypeRepository roomTypes;
    private final ProductRepository products;
    private final ProductOrderRepository orders;
    private final MongoTemplate mongo;
    private final boolean demoRevenue;

    public ShopDemoSeeder(ShopRepository shops, ServiceOfferingRepository offerings, RoomTypeRepository roomTypes,
                          ProductRepository products, ProductOrderRepository orders, MongoTemplate mongo,
                          @Value("${app.seed-demo-revenue:false}") boolean demoRevenue) {
        this.shops = shops;
        this.offerings = offerings;
        this.roomTypes = roomTypes;
        this.products = products;
        this.orders = orders;
        this.mongo = mongo;
        this.demoRevenue = demoRevenue;
    }

    @Override
    public void run(String... args) {
        if (products.count() > 0 || offerings.count() > 0) return;
        Instant now = Instant.now();

        Shop main = shops.existsById("shop1") ? shops.findById("shop1").orElseThrow() : shops.save(shop("shop1",
                "Pawfect สาขาหลัก", "สปาอาบน้ำตัดขนครบวงจร พร้อมห้องพักสัตว์เลี้ยงปรับอากาศ",
                "111 ถ.มหาวิทยาลัย อ.เมือง", "044-000-111", "ทุกวัน 09:00-19:00", now));
        Shop second = shops.save(shop(null, "Happy Paws สปาสัตว์เลี้ยง", "เน้นดูแลขนสุนัขพันธุ์เล็กและแมว",
                "45 ซ.ลาดพร้าว 71 กรุงเทพฯ", "02-000-2222", "จันทร์-เสาร์ 10:00-18:00", now.minusSeconds(3600)));

        // ใช้ id เดียวกับ DEMO ในหน้าจอง (frontend/core/api/booking.service.ts)
        offerings.saveAll(List.of(
                offering("svc-bath", main.getId(), "อาบน้ำ", "อาบน้ำ เป่าขน ทำความสะอาดหู", 300, 60),
                offering("svc-cut", main.getId(), "ตัดขน", "ตัดแต่งขนตามสายพันธุ์", 450, 90),
                offering(null, second.getId(), "อาบน้ำสปา", "อาบน้ำพร้อมสปาขน", 380, 75)));
        roomTypes.saveAll(List.of(
                room("room-std", main.getId(), "ห้องมาตรฐาน", "ห้องปรับอากาศ เหมาะกับสัตว์เลี้ยงตัวเล็ก-กลาง", 400, 2),
                room("room-vip", main.getId(), "ห้อง VIP", "ห้องกว้าง มีกล้องวงจรปิดให้ดูน้องได้", 700, 2)));

        String a = main.getId(), b = second.getId();
        List<Product> saved = products.saveAll(List.of(
                product(a, "อาหารสุนัขโตเต็มวัย 3 กก.", Product.Category.FOOD, Product.PetType.DOG, 420, 24, "สูตรไก่และข้าว โปรตีน 26%", now),
                product(a, "อาหารแมวสูตรปลาทูน่า 1.5 กก.", Product.Category.FOOD, Product.PetType.CAT, 280, 18, "เหมาะกับแมวโตทุกสายพันธุ์", now),
                product(a, "แชมพูอ่อนโยน สูตรขนนุ่ม 500 มล.", Product.Category.GROOMING, Product.PetType.DOG, 190, 30, "ค่า pH เหมาะกับผิวสุนัข", now),
                product(a, "ลูกบอลยางกัดเล่น", Product.Category.TOY, Product.PetType.DOG, 79, 3, "ยางธรรมชาติ ทนการกัด", now),
                product(a, "ปลอกคอผ้าพร้อมกระดิ่ง", Product.Category.ACCESSORY, Product.PetType.CAT, 120, 40, "ปรับขนาดได้ มีตัวล็อกนิรภัย", now),
                product(b, "แปรงหวีขนสลิกเกอร์", Product.Category.GROOMING, Product.PetType.DOG, 160, 15, "ขนแปรงนุ่ม ลดขนพันกัน", now),
                product(b, "ขนมแมวเลีย รสทูน่า (แพ็ก 12)", Product.Category.FOOD, Product.PetType.CAT, 150, 0, "ไม่เติมน้ำตาล", now),
                product(b, "ไม้ตกแมวขนนก", Product.Category.TOY, Product.PetType.CAT, 69, 22, "ยาว 90 ซม. เปลี่ยนหัวได้", now),
                product(b, "วิตามินบำรุงขนและผิวหนัง", Product.Category.HEALTH, Product.PetType.OTHER, 350, 12, "เสริมโอเมก้า 3 และ 6", now),
                product(b, "ที่นอนทรงโดนนุ่ม ไซซ์ M", Product.Category.ACCESSORY, Product.PetType.OTHER, 590, 8, "ซักเครื่องได้", now)));

        Random rnd = new Random(42);
        List<ProductOrder> demoOrders = new ArrayList<>();
        for (int d = 0; d < 45; d++) {
            int n = rnd.nextInt(3); // 0-2 ออเดอร์ต่อวัน
            for (int i = 0; i < n; i++) {
                ProductOrder o = new ProductOrder();
                o.setCustomerName("ลูกค้าตัวอย่าง");
                BigDecimal total = BigDecimal.ZERO;
                for (int k = 0, lines = 1 + rnd.nextInt(3); k < lines; k++) {
                    Product p = saved.get(rnd.nextInt(saved.size()));
                    int qty = 1 + rnd.nextInt(2);
                    o.getItems().add(new ProductOrder.Line(p.getId(), p.getShopId(), p.getName(), p.getPrice(), qty));
                    total = total.add(p.getPrice().multiply(BigDecimal.valueOf(qty)));
                }
                o.setTotal(total);
                o.setStatus(ProductOrder.Status.PAID);
                o.setCreatedAt(now.minus(d, ChronoUnit.DAYS).minus(rnd.nextInt(600), ChronoUnit.MINUTES));
                demoOrders.add(o);
            }
        }
        orders.saveAll(demoOrders);

        if (demoRevenue) seedDemoBookings(List.of(a, b), now, rnd);
    }

    /** ใบจองที่เสร็จแล้วแบบ Document ดิบ (รูปแบบเดียวกับที่ Spring Data เก็บ Booking: BigDecimal เป็น String) */
    private void seedDemoBookings(List<String> shopIds, Instant now, Random rnd) {
        for (int d = 0; d < 45; d++) {
            for (int i = 0, n = 1 + rnd.nextInt(3); i < n; i++) {
                boolean boarding = rnd.nextInt(3) == 0;
                int price = boarding ? 400 * (1 + rnd.nextInt(3)) : (rnd.nextBoolean() ? 300 : 450);
                Date at = Date.from(now.minus(d, ChronoUnit.DAYS).minus(rnd.nextInt(600), ChronoUnit.MINUTES));
                Document item = new Document("petId", "demo-pet")
                        .append("bookingType", boarding ? "boarding" : "grooming")
                        .append("unitPrice", String.valueOf(price));
                Document booking = new Document("userId", "demo-revenue")
                        .append("shopId", shopIds.get(rnd.nextInt(shopIds.size())))
                        .append("status", "COMPLETED")
                        .append("totalPrice", String.valueOf(price))
                        .append("note", "[demo-revenue]")
                        .append("createdAt", at).append("updatedAt", at)
                        .append("items", List.of(item))
                        .append("history", List.of());
                mongo.insert(booking, BookingReadAdapter.BOOKINGS);
            }
        }
    }

    private static Shop shop(String id, String name, String desc, String address, String phone, String hours, Instant at) {
        Shop s = new Shop(name);
        s.setId(id == null ? Shop.newId() : id);
        s.setDescription(desc);
        s.setAddress(address);
        s.setPhone(phone);
        s.setOpeningHours(hours);
        s.setCreatedAt(at);
        return s;
    }

    private static ServiceOffering offering(String id, String shopId, String name, String desc, int price, int minutes) {
        ServiceOffering s = new ServiceOffering();
        s.setId(id);
        s.setShopId(shopId);
        s.setName(name);
        s.setDescription(desc);
        s.setPrice(BigDecimal.valueOf(price));
        s.setDurationMinutes(minutes);
        return s;
    }

    private static RoomType room(String id, String shopId, String name, String desc, int pricePerNight, int count) {
        RoomType r = new RoomType();
        r.setId(id);
        r.setShopId(shopId);
        r.setName(name);
        r.setDescription(desc);
        r.setPricePerNight(BigDecimal.valueOf(pricePerNight));
        r.setRoomCount(count);
        return r;
    }

    private static Product product(String shopId, String name, Product.Category c, Product.PetType t,
                                   int price, int stock, String desc, Instant at) {
        Product p = new Product();
        p.setShopId(shopId);
        p.setName(name);
        p.setCategory(c);
        p.setPetType(t);
        p.setPrice(BigDecimal.valueOf(price));
        p.setStock(stock);
        p.setDescription(desc);
        p.setCreatedAt(at);
        return p;
    }
}
