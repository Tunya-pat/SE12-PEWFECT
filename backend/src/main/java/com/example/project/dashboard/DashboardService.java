package com.example.project.dashboard;

import com.example.project.dashboard.DashboardSummary.DailyPoint;
import com.example.project.dashboard.DashboardSummary.ShopRevenue;
import com.example.project.product.ProductOrder;
import com.example.project.product.ProductRepository;
import com.example.project.shop.BookingReadAdapter;
import com.example.project.shop.Shop;
import com.example.project.shop.ShopRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

/**
 * Dashboard รวมยอดรายได้ ไม่เก็บรายได้ซ้ำอีกชุด แต่รวมจากแหล่งจริงตอนเรียก:
 *  - อาบน้ำตัดขน / ฝากเลี้ยง  : ใบจองที่ให้บริการเสร็จแล้ว (อ่านผ่าน BookingReadAdapter)
 *  - ขายสินค้า                : product_orders ที่ไม่ถูกยกเลิก
 * เมื่อทีมชำระเงินเสร็จ ให้เพิ่มแหล่งที่สามที่นี่ที่เดียว (ดู method sales)
 */
@Service
public class DashboardService {
    private static final ZoneId ZONE = ZoneId.of("Asia/Bangkok");

    private final BookingReadAdapter bookings;
    private final ShopRepository shops;
    private final ProductRepository products;
    private final MongoTemplate mongo;

    public DashboardService(BookingReadAdapter bookings, ShopRepository shops, ProductRepository products, MongoTemplate mongo) {
        this.bookings = bookings;
        this.shops = shops;
        this.products = products;
        this.mongo = mongo;
    }

    /** รายการขาย 1 บรรทัด: ร้านไหน ประเภทรายได้อะไร เท่าไร เมื่อไร และเป็นของธุรกรรม (ใบจอง/คำสั่งซื้อ) ใด */
    private record Sale(String txId, String shopId, String source, String label, BigDecimal amount, Instant at) {}

    private static final List<String> SOURCES = List.of("GROOMING", "BOARDING", "PRODUCT");

    public DashboardSummary summary(int days, String shopId) {
        LocalDate today = LocalDate.now(ZONE);
        LocalDate start = today.minusDays(days - 1L);
        LocalDate prevStart = start.minusDays(days);

        List<Sale> all = sales(shopId, prevStart.atStartOfDay(ZONE).toInstant());
        Instant from = start.atStartOfDay(ZONE).toInstant();
        Instant to = today.plusDays(1).atStartOfDay(ZONE).toInstant();

        BigDecimal total = BigDecimal.ZERO;
        BigDecimal previous = BigDecimal.ZERO;
        Set<String> txIds = new HashSet<>();
        Map<String, BigDecimal> bySource = zeroBySource();
        Map<LocalDate, Map<String, BigDecimal>> daily = new TreeMap<>();
        Map<LocalDate, Set<String>> dailyTx = new TreeMap<>();
        for (LocalDate d = start; !d.isAfter(today); d = d.plusDays(1)) {
            daily.put(d, zeroBySource());
            dailyTx.put(d, new HashSet<>());
        }
        Map<String, BigDecimal> shopAmount = new LinkedHashMap<>();
        Map<String, Set<String>> shopTx = new LinkedHashMap<>();

        for (Sale s : all) {
            if (s.at().isBefore(from)) {
                previous = previous.add(s.amount());
            } else if (s.at().isBefore(to)) {
                total = total.add(s.amount());
                txIds.add(s.txId());
                bySource.merge(s.source(), s.amount(), BigDecimal::add);
                LocalDate day = s.at().atZone(ZONE).toLocalDate();
                daily.get(day).merge(s.source(), s.amount(), BigDecimal::add);
                dailyTx.get(day).add(s.txId());
                shopAmount.merge(s.shopId(), s.amount(), BigDecimal::add);
                shopTx.computeIfAbsent(s.shopId(), k -> new HashSet<>()).add(s.txId());
            }
        }

        Map<String, String> names = shopNames();
        List<ShopRevenue> top = shopAmount.entrySet().stream()
                .map(e -> new ShopRevenue(e.getKey(), names.getOrDefault(e.getKey(), "ร้านที่ถูกลบแล้ว"),
                        e.getValue(), shopTx.get(e.getKey()).size()))
                .sorted(Comparator.comparing(ShopRevenue::amount).reversed())
                .limit(5)
                .toList();

        List<DailyPoint> dailyPoints = daily.entrySet().stream()
                .map(e -> new DailyPoint(e.getKey().toString(),
                        e.getValue().values().stream().reduce(BigDecimal.ZERO, BigDecimal::add),
                        dailyTx.get(e.getKey()).size(), e.getValue()))
                .toList();

        return new DashboardSummary(total, previous, txIds.size(), shops.count(), products.count(), bySource, dailyPoints, top);
    }

    /** รายการขายของวันที่เลือก เรียงจากล่าสุดขึ้นก่อน (ใช้ตอนกดแท่งกราฟ) */
    public List<DaySale> day(LocalDate date, String shopId) {
        Instant from = date.atStartOfDay(ZONE).toInstant();
        Instant to = date.plusDays(1).atStartOfDay(ZONE).toInstant();
        Map<String, String> names = shopNames();
        return sales(shopId, from).stream()
                .filter(s -> s.at().isBefore(to))
                .sorted(Comparator.comparing(Sale::at).reversed())
                .map(s -> new DaySale(s.txId(), s.source(), s.shopId(),
                        names.getOrDefault(s.shopId(), "ร้านที่ถูกลบแล้ว"), s.label(), s.amount(), s.at()))
                .toList();
    }

    private static Map<String, BigDecimal> zeroBySource() {
        Map<String, BigDecimal> m = new LinkedHashMap<>();
        for (String s : SOURCES) m.put(s, BigDecimal.ZERO);
        return m;
    }

    private Map<String, String> shopNames() {
        Map<String, String> names = new LinkedHashMap<>();
        for (Shop sh : shops.findAll()) names.put(sh.getId(), sh.getName());
        return names;
    }

    private static String tail(String id) {
        return id == null ? "" : id.substring(Math.max(0, id.length() - 6));
    }

    /** รวมรายการขายจากทุกแหล่ง ตั้งแต่เวลา since เป็นต้นไป (ว่าง shopId = ทุกร้าน) */
    private List<Sale> sales(String shopId, Instant since) {
        boolean oneShop = StringUtils.hasText(shopId);
        List<Sale> out = new ArrayList<>();

        for (BookingReadAdapter.CompletedBooking b : bookings.findCompleted(shopId)) {
            if (b.completedAt().isBefore(since) || b.shopId() == null) continue;
            for (BookingReadAdapter.Line l : b.lines()) {
                String label = ("BOARDING".equals(l.type()) ? "ฝากเลี้ยง" : "อาบน้ำ/ตัดขน") + " (ใบจอง #" + tail(b.bookingId()) + ")";
                out.add(new Sale("booking:" + b.bookingId(), b.shopId(), l.type(), label, l.amount(), b.completedAt()));
            }
        }

        Query q = new Query(Criteria.where("createdAt").gte(since).and("status").ne(ProductOrder.Status.CANCELLED));
        for (ProductOrder o : mongo.find(q, ProductOrder.class)) {
            for (ProductOrder.Line l : o.getItems()) {
                if (oneShop && !shopId.equals(l.getShopId())) continue;
                out.add(new Sale("order:" + o.getId(), l.getShopId(), "PRODUCT",
                        l.getName() + " × " + l.getQuantity() + " (คำสั่งซื้อ #" + tail(o.getId()) + ")",
                        l.getUnitPrice().multiply(BigDecimal.valueOf(l.getQuantity())), o.getCreatedAt()));
            }
        }
        return out;
    }
}
