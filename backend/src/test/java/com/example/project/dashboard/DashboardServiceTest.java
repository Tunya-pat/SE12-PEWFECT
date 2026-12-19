package com.example.project.dashboard;

import com.example.project.product.ProductRepository;
import com.example.project.shop.BookingReadAdapter;
import com.example.project.shop.ShopRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DashboardServiceTest {
    @Mock BookingReadAdapter bookings;
    @Mock ShopRepository shops;
    @Mock ProductRepository products;
    @Mock MongoTemplate mongo;
    DashboardService service;

    @BeforeEach void setUp() { service = new DashboardService(bookings, shops, products, mongo); }

    @Test void summary_shouldReturnZeroRevenueWhenThereAreNoSales() {
        when(bookings.findCompleted(null)).thenReturn(List.of());
        when(mongo.find(any(Query.class), eq(com.example.project.product.ProductOrder.class))).thenReturn(List.of());
        when(shops.findAll()).thenReturn(List.of());
        when(shops.count()).thenReturn(0L);
        when(products.count()).thenReturn(0L);
        DashboardSummary result = service.summary(7, null);
        assertEquals(0, result.totalRevenue().compareTo(BigDecimal.ZERO));
        assertEquals(0, result.transactionCount());
        assertEquals(7, result.daily().size());
    }

    @Test void day_shouldReturnEmptyListWhenNoTransactionsExist() {
        when(shops.findAll()).thenReturn(List.of());
        when(bookings.findCompleted(null)).thenReturn(List.of());
        when(mongo.find(any(Query.class), eq(com.example.project.product.ProductOrder.class))).thenReturn(List.of());
        assertTrue(service.day(LocalDate.now(java.time.ZoneId.of("Asia/Bangkok")), null).isEmpty());
    }

    @Test void summary_shouldAggregateCompletedBookingRevenueBySource() {
        java.time.Instant completedAt = java.time.Instant.now();
        when(bookings.findCompleted(null)).thenReturn(List.of(
                new BookingReadAdapter.CompletedBooking("booking-123456", "shop-1", completedAt, List.of(
                        new BookingReadAdapter.Line("GROOMING", new BigDecimal("300.00")),
                        new BookingReadAdapter.Line("BOARDING", new BigDecimal("200.00"))))));
        when(mongo.find(any(Query.class), eq(com.example.project.product.ProductOrder.class))).thenReturn(List.of());
        when(shops.findAll()).thenReturn(List.of());
        when(shops.count()).thenReturn(1L);
        when(products.count()).thenReturn(0L);

        DashboardSummary result = service.summary(7, null);

        assertEquals(0, result.totalRevenue().compareTo(new BigDecimal("500.00")));
        assertEquals(1, result.transactionCount());
        assertEquals(0, result.bySource().get("GROOMING").compareTo(new BigDecimal("300.00")));
        assertEquals(0, result.bySource().get("BOARDING").compareTo(new BigDecimal("200.00")));
    }

}
