package com.example.project.booking;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;

/** Unit test ของ BoardingService (S4 จองฝากเลี้ยง): ตรวจกฎวันที่ ราคา การจองห้อง และการคืนห้องเมื่อบันทึกล้มเหลว */
@ExtendWith(MockitoExtension.class)
class BoardingServiceTest {

    private static final ZoneId BKK = ZoneId.of("Asia/Bangkok");

    @Mock BookingRepository bookings;
    @Mock NotificationRepository notifications;
    @Mock InventoryService inventory;

    BoardingService service;

    @BeforeEach
    void setUp() {
        service = new BoardingService(bookings, notifications, inventory);
    }

    private static LocalDate today() { return LocalDate.now(BKK); }

    private Booking create(String in, String out) {
        return service.create("u1", "shop1", "note", "pet1", "room-std", in, out, new BigDecimal("400"));
    }

    private static int statusOf(ResponseStatusException e) { return e.getStatusCode().value(); }

    // ---------- ข้อมูลไม่ถูกต้อง: ต้อง 400 และต้องไม่แตะห้องเลย ----------

    @Test
    void missingPetId_is400() {
        ResponseStatusException e = assertThrows(ResponseStatusException.class, () ->
                service.create("u1", "shop1", null, null, "room-std", "2099-01-01", "2099-01-02", new BigDecimal("400")));
        assertEquals(400, statusOf(e));
        verifyNoInteractions(inventory);
    }

    @Test
    void blankRoomType_is400() {
        ResponseStatusException e = assertThrows(ResponseStatusException.class, () ->
                service.create("u1", "shop1", null, "pet1", " ", "2099-01-01", "2099-01-02", new BigDecimal("400")));
        assertEquals(400, statusOf(e));
    }

    @Test
    void missingPrice_is400() {
        ResponseStatusException e = assertThrows(ResponseStatusException.class, () ->
                service.create("u1", "shop1", null, "pet1", "room-std", "2099-01-01", "2099-01-02", null));
        assertEquals(400, statusOf(e));
    }

    @Test
    void badDateFormat_is400() {
        ResponseStatusException e = assertThrows(ResponseStatusException.class, () -> create("21-12-2099", "2099-12-23"));
        assertEquals(400, statusOf(e));
    }

    @Test
    void checkOutEqualsCheckIn_is400() {
        ResponseStatusException e = assertThrows(ResponseStatusException.class, () -> create("2099-01-01", "2099-01-01"));
        assertEquals(400, statusOf(e));
        verifyNoInteractions(inventory);
    }

    @Test
    void checkOutBeforeCheckIn_is400() {
        ResponseStatusException e = assertThrows(ResponseStatusException.class, () -> create("2099-01-05", "2099-01-01"));
        assertEquals(400, statusOf(e));
    }

    @Test
    void checkInYesterday_is400() {
        String yesterday = today().minusDays(1).toString();
        ResponseStatusException e = assertThrows(ResponseStatusException.class, () -> create(yesterday, today().plusDays(2).toString()));
        assertEquals(400, statusOf(e));
        verifyNoInteractions(inventory);
    }

    // ---------- ห้องไม่ว่าง ----------

    @Test
    void roomNotAvailable_is409AndSavesNothing() {
        when(inventory.reserveNights(eq("room-std"), any(LocalDate.class), any(LocalDate.class))).thenReturn(false);
        ResponseStatusException e = assertThrows(ResponseStatusException.class, () -> create("2099-01-01", "2099-01-04"));
        assertEquals(409, statusOf(e));
        verify(bookings, never()).save(any(Booking.class));
    }

    // ---------- สำเร็จ ----------

    @Test
    void threeNights_priceIsRateTimesNights() {
        when(inventory.reserveNights(eq("room-std"), any(LocalDate.class), any(LocalDate.class))).thenReturn(true);
        when(bookings.save(any(Booking.class))).thenAnswer(i -> i.getArgument(0));

        Booking b = create("2099-01-01", "2099-01-04"); // คืนที่ 1, 2, 3 (วันออกไม่นับ)

        assertEquals(BookingStatus.PENDING, b.status);
        assertEquals(0, b.totalPrice.compareTo(new BigDecimal("1200")));
        assertEquals(1, b.items.size());
        assertEquals("boarding", b.items.get(0).bookingType);
        assertEquals("2099-01-01", b.items.get(0).checkIn);
        assertEquals("2099-01-04", b.items.get(0).checkOut);
        verify(inventory).reserveNights("room-std", LocalDate.of(2099, 1, 1), LocalDate.of(2099, 1, 4));
        verify(notifications).save(any(Notification.class));
    }

    @Test
    void checkInToday_oneNight_isAllowed() {
        when(inventory.reserveNights(eq("room-std"), any(LocalDate.class), any(LocalDate.class))).thenReturn(true);
        when(bookings.save(any(Booking.class))).thenAnswer(i -> i.getArgument(0));

        Booking b = create(today().toString(), today().plusDays(1).toString());

        assertEquals(0, b.totalPrice.compareTo(new BigDecimal("400")));
    }

    // ---------- บันทึกใบจองล้มเหลว: ต้องคืนห้อง ----------

    @Test
    void saveFails_releasesTheNightsAndRethrows() {
        when(inventory.reserveNights(eq("room-std"), any(LocalDate.class), any(LocalDate.class))).thenReturn(true);
        when(bookings.save(any(Booking.class))).thenThrow(new RuntimeException("db down"));

        assertThrows(RuntimeException.class, () -> create("2099-01-01", "2099-01-04"));

        verify(inventory).releaseNights("room-std", LocalDate.of(2099, 1, 1), LocalDate.of(2099, 1, 4));
    }
}
