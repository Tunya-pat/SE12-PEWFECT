package com.example.project.booking;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;

/** Unit test ของ BookingService (S4): ใช้ mock แทนฐานข้อมูล ตรวจเฉพาะ logic ของ Service */
@ExtendWith(MockitoExtension.class)
class BookingServiceTest {

    @Mock BookingRepository bookingRepo;
    @Mock TimeSlotRepository slotRepo;
    @Mock NotificationRepository notifRepo;
    @Mock MongoTemplate mongo;
    @Mock InventoryService inventory;

    BookingService service;

    @BeforeEach
    void setUp() {
        service = new BookingService(bookingRepo, slotRepo, notifRepo, mongo, inventory);
    }

    private static Booking booking(BookingStatus status) {
        Booking b = new Booking();
        b.id = "b1";
        b.userId = "u1";
        b.shopId = "shop1";
        b.status = status;
        b.items = new ArrayList<>();
        b.history = new ArrayList<>();
        return b;
    }

    private static BookingItem groomingItem(String slotId, String price) {
        BookingItem it = new BookingItem();
        it.bookingType = "grooming";
        it.timeSlotId = slotId;
        it.unitPrice = new BigDecimal(price);
        return it;
    }

    // ---------- createBooking ----------

    @Test
    void createBooking_noItems_throwsIllegalArgument() {
        Booking req = booking(BookingStatus.PENDING);
        assertThrows(IllegalArgumentException.class, () -> service.createBooking(req));
    }

    @Test
    void createBooking_nullItems_throwsIllegalArgument() {
        Booking req = booking(BookingStatus.PENDING);
        req.items = null;
        assertThrows(IllegalArgumentException.class, () -> service.createBooking(req));
    }

    @Test
    void createBooking_boardingItem_mustUseBoardingEndpoint() {
        Booking req = booking(BookingStatus.PENDING);
        BookingItem it = new BookingItem();
        it.bookingType = "boarding";
        req.items.add(it);
        assertThrows(IllegalArgumentException.class, () -> service.createBooking(req));
        verifyNoInteractions(mongo);
    }

    @Test
    void createBooking_slotFull_throwsIllegalStateAndSavesNothing() {
        // mongo.findAndModify ที่ไม่ได้ stub จะคืน null = ช่วงเวลาเต็มหรือปิดรับ
        Booking req = booking(BookingStatus.PENDING);
        req.items.add(groomingItem("slot1", "300"));
        assertThrows(IllegalStateException.class, () -> service.createBooking(req));
        verify(bookingRepo, never()).save(any(Booking.class));
    }

    @Test
    void createBooking_ok_sumsPriceAndStartsPending() {
        when(mongo.findAndModify(any(Query.class), any(Update.class), any(FindAndModifyOptions.class), eq(TimeSlot.class)))
                .thenReturn(new TimeSlot());
        when(bookingRepo.save(any(Booking.class))).thenAnswer(i -> i.getArgument(0));

        Booking req = booking(BookingStatus.CONFIRMED); // ต้องถูกบังคับให้เป็น PENDING เสมอ
        req.items.add(groomingItem("slot1", "300"));
        req.items.add(groomingItem("slot2", "450"));

        Booking saved = service.createBooking(req);

        assertEquals(BookingStatus.PENDING, saved.status);
        assertEquals(0, saved.totalPrice.compareTo(new BigDecimal("750")));
        assertEquals(1, saved.history.size());
        verify(notifRepo).save(any(Notification.class));
    }

    // ---------- changeStatus ----------

    @Test
    void changeStatus_cancel_releasesStockAndRecordsReason() {
        Booking b = booking(BookingStatus.PENDING);
        b.items.add(groomingItem("slot1", "300"));
        when(bookingRepo.findById("b1")).thenReturn(Optional.of(b));
        when(bookingRepo.save(any(Booking.class))).thenAnswer(i -> i.getArgument(0));

        Booking result = service.changeStatus("b1", Map.of("status", "CANCELLED", "changedBy", "u1", "reason", "test"));

        assertEquals(BookingStatus.CANCELLED, result.status);
        assertEquals("test", result.cancelReason);
        assertNotNull(result.cancelledAt);
        assertEquals(1, result.history.size());
        verify(inventory).releaseBooking(result);
    }

    @Test
    void changeStatus_reject_releasesStockAndRecordsReason() {
        Booking b = booking(BookingStatus.PENDING);
        when(bookingRepo.findById("b1")).thenReturn(Optional.of(b));
        when(bookingRepo.save(any(Booking.class))).thenAnswer(i -> i.getArgument(0));

        Booking result = service.changeStatus("b1", Map.of("status", "REJECTED", "reason", "full"));

        assertEquals(BookingStatus.REJECTED, result.status);
        assertEquals("full", result.rejectReason);
        verify(inventory).releaseBooking(result);
    }

    @Test
    void changeStatus_confirm_doesNotReleaseStock() {
        Booking b = booking(BookingStatus.PENDING);
        when(bookingRepo.findById("b1")).thenReturn(Optional.of(b));
        when(bookingRepo.save(any(Booking.class))).thenAnswer(i -> i.getArgument(0));

        Booking result = service.changeStatus("b1", Map.of("status", "CONFIRMED"));

        assertEquals(BookingStatus.CONFIRMED, result.status);
        verify(inventory, never()).releaseBooking(any(Booking.class));
    }

    @Test
    void changeStatus_fromFinishedStatus_throwsIllegalStateAndNeverReleasesTwice() {
        for (BookingStatus finished : new BookingStatus[] {
                BookingStatus.CANCELLED, BookingStatus.REJECTED, BookingStatus.COMPLETED }) {
            Booking b = booking(finished);
            when(bookingRepo.findById("b1")).thenReturn(Optional.of(b));
            assertThrows(IllegalStateException.class,
                    () -> service.changeStatus("b1", Map.of("status", "CANCELLED")), "from " + finished);
        }
        verify(inventory, never()).releaseBooking(any(Booking.class));
        verify(bookingRepo, never()).save(any(Booking.class));
    }

    @Test
    void changeStatus_missingStatus_throwsIllegalArgument() {
        when(bookingRepo.findById("b1")).thenReturn(Optional.of(booking(BookingStatus.PENDING)));
        assertThrows(IllegalArgumentException.class, () -> service.changeStatus("b1", Map.of()));
    }

    @Test
    void changeStatus_unknownStatusValue_throwsIllegalArgument() {
        when(bookingRepo.findById("b1")).thenReturn(Optional.of(booking(BookingStatus.PENDING)));
        assertThrows(IllegalArgumentException.class, () -> service.changeStatus("b1", Map.of("status", "FOO")));
    }

    @Test
    void changeStatus_bookingNotFound_throwsNoSuchElement() {
        when(bookingRepo.findById("nope")).thenReturn(Optional.empty());
        assertThrows(NoSuchElementException.class, () -> service.changeStatus("nope", Map.of("status", "CANCELLED")));
    }
}
