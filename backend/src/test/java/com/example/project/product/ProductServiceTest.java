package com.example.project.product;

import com.example.project.shop.ShopRepository;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ProductServiceTest {
    @Mock ProductRepository products;
    @Mock ShopRepository shops;
    @Mock MongoTemplate mongo;
    ProductService service;

    @BeforeEach void setUp() { service = new ProductService(products, shops, mongo); }

    private Product sample() {
        Product p = new Product();
        p.setId("p1"); p.setShopId("s1"); p.setName("อาหารสุนัข");
        p.setCategory(Product.Category.FOOD); p.setPetType(Product.PetType.DOG);
        p.setPrice(new BigDecimal("250")); p.setStock(10); p.setActive(true);
        return p;
    }

    @Test void search_shouldReturnProductsMatchingFilters() {
        Product p = sample();
        when(mongo.find(any(Query.class), eq(Product.class))).thenReturn(List.of(p));
        List<Product> result = service.search("s1", Product.Category.FOOD, Product.PetType.DOG, "อาหาร", false);
        assertEquals(1, result.size());
        assertEquals("อาหารสุนัข", result.get(0).getName());
        ArgumentCaptor<Query> captor = ArgumentCaptor.forClass(Query.class);
        verify(mongo).find(captor.capture(), eq(Product.class));
        assertNotNull(captor.getValue());
    }

    @Test void search_shouldIncludeInactiveWhenRequested() {
        when(mongo.find(any(Query.class), eq(Product.class))).thenReturn(List.of(sample()));
        assertEquals(1, service.search(null, null, null, null, true).size());
        verify(mongo).find(any(Query.class), eq(Product.class));
    }

    @Test void create_shouldSaveProductAndSetCreatedAt() {
        Product p = sample(); p.setId("client-id");
        when(shops.existsById("s1")).thenReturn(true);
        when(products.save(any(Product.class))).thenAnswer(i -> i.getArgument(0));
        Product saved = service.create(p);
        assertNull(saved.getId());
        assertNotNull(saved.getCreatedAt());
        verify(products).save(p);
    }

    @Test void create_shouldRejectUnknownShop() {
        when(shops.existsById("missing")).thenReturn(false);
        Product p = sample(); p.setShopId("missing");
        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> service.create(p));
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        verify(products, never()).save(any());
    }

    @Test void get_shouldReturnNotFoundForUnknownProduct() {
        when(products.findById("missing")).thenReturn(Optional.empty());
        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> service.get("missing"));
        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
    }
}
