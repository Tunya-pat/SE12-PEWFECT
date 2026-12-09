package com.example.project.product;

import com.example.project.shop.ShopRepository;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ProductService {
    private final ProductRepository products;
    private final ShopRepository shops;
    private final MongoTemplate mongo;

    public ProductService(ProductRepository products, ShopRepository shops, MongoTemplate mongo) {
        this.products = products;
        this.shops = shops;
        this.mongo = mongo;
    }

    public List<Product> search(String shopId, Product.Category category, Product.PetType petType,
                                String q, boolean includeInactive) {
        List<Criteria> filters = new ArrayList<>();
        if (StringUtils.hasText(shopId)) filters.add(Criteria.where("shopId").is(shopId));
        if (category != null) filters.add(Criteria.where("category").is(category));
        if (petType != null) filters.add(Criteria.where("petType").is(petType));
        if (!includeInactive) filters.add(Criteria.where("active").is(true));
        if (StringUtils.hasText(q)) filters.add(Criteria.where("name").regex(Pattern.quote(q.trim()), "i"));

        Query query = new Query().with(Sort.by("name"));
        if (!filters.isEmpty()) query.addCriteria(new Criteria().andOperator(filters));
        return mongo.find(query, Product.class);
    }

    public Product get(String id) {
        return products.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "ไม่พบสินค้า"));
    }

    public Product create(Product in) {
        requireShop(in.getShopId());
        in.setId(null);
        in.setCreatedAt(Instant.now());
        return products.save(in);
    }

    public Product update(String id, Product in) {
        Product cur = get(id);
        requireShop(in.getShopId());
        cur.setShopId(in.getShopId());
        cur.setName(in.getName());
        cur.setCategory(in.getCategory());
        cur.setPetType(in.getPetType());
        cur.setPrice(in.getPrice());
        cur.setStock(in.getStock());
        cur.setDescription(in.getDescription());
        cur.setImageUrl(in.getImageUrl());
        cur.setActive(in.isActive());
        return products.save(cur);
    }

    public void delete(String id) {
        get(id);
        products.deleteById(id);
    }

    private void requireShop(String shopId) {
        if (!shops.existsById(shopId)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "ไม่พบร้านค้าที่เลือก");
    }
}
