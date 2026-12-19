package com.example.project.shop;

import com.example.project.admin.platform.repository.PlatformSettingRepository;
import com.example.project.admin.verification.repository.ShopVerificationRepository;
import com.example.project.product.ProductRepository;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ShopServiceTest {
    @Mock ShopRepository shops;
    @Mock ServiceOfferingRepository offerings;
    @Mock RoomTypeRepository roomTypes;
    @Mock ProductRepository products;
    @Mock BookingReadAdapter bookings;
    @Mock ShopVerificationRepository verifications;
    @Mock PlatformSettingRepository settings;
    @Mock MongoTemplate mongo;
    ShopService service;

    @BeforeEach void setUp() {
        service = new ShopService(shops, offerings, roomTypes, products, bookings, verifications, settings, mongo);
    }
    private Shop shop(String id, String name, Shop.Status status) {
        Shop s = new Shop(name); s.setId(id); s.setAddress("Bangkok"); s.setStatus(status); return s;
    }

    @Test void list_shouldFilterByNameAndStatus() {
        when(shops.findAll(any(Sort.class))).thenReturn(List.of(
            shop("1", "Happy Pet", Shop.Status.OPEN), shop("2", "Cute Cat", Shop.Status.CLOSED)));
        List<Shop> result = service.list(" happy ", Shop.Status.OPEN);
        assertEquals(1, result.size());
        assertEquals("Happy Pet", result.get(0).getName());
    }

    @Test void list_shouldReturnAllWhenFiltersAreEmpty() {
        when(shops.findAll(any(Sort.class))).thenReturn(List.of(
            shop("1", "Happy Pet", Shop.Status.OPEN), shop("2", "Cute Cat", Shop.Status.CLOSED)));
        assertEquals(2, service.list(null, null).size());
    }

    @Test void get_shouldReturnShopWhenIdExists() {
        when(shops.findById("s1")).thenReturn(Optional.of(shop("s1", "Happy Pet", Shop.Status.OPEN)));
        assertEquals("Happy Pet", service.get("s1").getName());
    }

    @Test void get_shouldReturnNotFoundWhenIdDoesNotExist() {
        when(shops.findById("missing")).thenReturn(Optional.empty());
        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> service.get("missing"));
        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
    }

    @Test void directory_shouldPutOpenShopsBeforeClosedShops() {
        when(shops.findAll(any(Sort.class))).thenReturn(List.of(
            shop("2", "A Closed", Shop.Status.CLOSED), shop("1", "Z Open", Shop.Status.OPEN)));
        when(offerings.findByShopId(anyString())).thenReturn(List.of());
        when(roomTypes.findByShopId(anyString())).thenReturn(List.of());
        when(products.countByShopIdAndActive(anyString(), eq(true))).thenReturn(0L);
        List<ShopSummary> result = service.directory(null, null);
        assertEquals(2, result.size());
        assertEquals("Z Open", result.get(0).name());
        assertEquals("A Closed", result.get(1).name());
    }

    @Test void findOwnedShop_shouldFindShopByOwnerIdWhenAccountIdIsNotShopId() {
        Shop owned = shop("shop-1", "Happy Pet", Shop.Status.OPEN);
        owned.setOwnerId("owner-1");
        when(shops.findById("owner-1")).thenReturn(Optional.empty());
        when(shops.findFirstByOwnerIdOrderByCreatedAtAscIdAsc("owner-1")).thenReturn(Optional.of(owned));

        Optional<Shop> result = service.findOwnedShop("owner-1");

        assertTrue(result.isPresent());
        assertEquals("shop-1", result.get().getId());
    }

    @Test void delete_shouldRejectWhenShopHasActiveBookings() {
        Shop existing = shop("shop-1", "Happy Pet", Shop.Status.OPEN);
        when(shops.findById("shop-1")).thenReturn(Optional.of(existing));
        when(bookings.countActiveByShop("shop-1")).thenReturn(2L);
        com.example.project.account.model.User admin = new com.example.project.account.model.User(
                "admin-1", "admin@example.com", null, "hash", "Admin", null, List.of("ADMIN"),
                "ACTIVE", "LOCAL", null, null, "1", java.time.Instant.now(), java.time.Instant.now());

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> service.delete(admin, "shop-1"));

        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        verify(shops, never()).deleteById(anyString());
        verify(products, never()).deleteByShopId(anyString());
    }

    @Test void delete_shouldRemoveShopAndItsCatalogWhenNoActiveBookings() {
        Shop existing = shop("shop-1", "Happy Pet", Shop.Status.OPEN);
        when(shops.findById("shop-1")).thenReturn(Optional.of(existing));
        when(bookings.countActiveByShop("shop-1")).thenReturn(0L);
        com.example.project.account.model.User admin = new com.example.project.account.model.User(
                "admin-1", "admin@example.com", null, "hash", "Admin", null, List.of("ADMIN"),
                "ACTIVE", "LOCAL", null, null, "1", java.time.Instant.now(), java.time.Instant.now());

        assertDoesNotThrow(() -> service.delete(admin, "shop-1"));

        verify(products).deleteByShopId("shop-1");
        verify(offerings).deleteByShopId("shop-1");
        verify(roomTypes).deleteByShopId("shop-1");
        verify(shops).deleteById("shop-1");
    }

}
