package com.example.project.servicestatus;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import com.example.project.chat.ChatService;
import com.example.project.chat.MessageType;
import com.example.project.TestBookings;
import com.example.project.booking.Booking;
import com.example.project.booking.BookingRepository;
import com.example.project.placeholder.PetProfileRepository;
import com.example.project.placeholder.ServiceType;
import com.example.project.placeholder.DemoShopRepository;
import com.example.project.placeholder.DemoUserRepository;

class ServiceStatusServiceTest {
    private ServiceStatusLogRepository logs;
    private BookingRepository bookings;
    private ChatService chat;
    private ServiceStatusService service;

    @BeforeEach
    void setUp() {
        logs = mock(ServiceStatusLogRepository.class);
        bookings = mock(BookingRepository.class);
        chat = mock(ChatService.class);
        service = new ServiceStatusService(logs, bookings, mock(PetProfileRepository.class),
                mock(DemoShopRepository.class), mock(DemoUserRepository.class), chat);
        when(bookings.findById("b1")).thenReturn(Optional.of(TestBookings.of("c1", "p1", "s1", ServiceType.GROOMING, Instant.now())));
        when(logs.save(any())).thenAnswer(inv -> inv.getArgument(0));
    }

    private void currentIs(ServiceStatus status) {
        when(logs.findFirstByBookingIdOrderByUpdatedAtDesc("b1"))
                .thenReturn(Optional.ofNullable(status).map(s -> new ServiceStatusLog("b1", s, Instant.now())));
    }

    @Test
    void flowsFollowTheDocumentOrder() {
        assertThat(StatusFlow.stepsFor(ServiceType.GROOMING)).containsExactly(
                ServiceStatus.WAITING, ServiceStatus.BATHING, ServiceStatus.GROOMING, ServiceStatus.COMPLETED);
        assertThat(StatusFlow.next(ServiceType.BOARDING, ServiceStatus.WAITING)).isEqualTo(ServiceStatus.BOARDING);
        assertThat(StatusFlow.next(ServiceType.GROOMING, null)).isEqualTo(ServiceStatus.WAITING);
    }

    @Test
    void stepsDependOnBookedServices() {
        java.util.Map<String, String> names = java.util.Map.of("svc-bath", "อาบน้ำ", "svc-cut", "ตัดขน", "svc-x", "บริการพิเศษ");
        Booking bathOnly = TestBookings.of("c1", "p1", "s1", ServiceType.GROOMING, Instant.now());
        bathOnly.items.get(0).serviceId = "svc-bath";
        assertThat(StatusFlow.stepsFor(bathOnly, names::get)).containsExactly(
                ServiceStatus.WAITING, ServiceStatus.BATHING, ServiceStatus.COMPLETED);

        Booking bathAndCut = TestBookings.of("c1", "p1", "s1", ServiceType.GROOMING, Instant.now());
        bathAndCut.items.get(0).serviceId = "svc-cut";
        var second = new com.example.project.booking.BookingItem();
        second.petId = "p1";
        second.bookingType = "grooming";
        second.serviceId = "svc-bath";
        bathAndCut.items.add(second);
        assertThat(StatusFlow.stepsFor(bathAndCut, names::get)).containsExactly(
                ServiceStatus.WAITING, ServiceStatus.BATHING, ServiceStatus.GROOMING, ServiceStatus.COMPLETED);
        assertThat(StatusFlow.serviceLabel(StatusFlow.stepsFor(bathAndCut, names::get))).isEqualTo("อาบน้ำ + ตัดขน");

        Booking unknown = TestBookings.of("c1", "p1", "s1", ServiceType.GROOMING, Instant.now());
        unknown.items.get(0).serviceId = "svc-x";
        assertThat(StatusFlow.stepsFor(unknown, names::get)).containsExactly(
                ServiceStatus.WAITING, ServiceStatus.BATHING, ServiceStatus.GROOMING, ServiceStatus.COMPLETED);

        Booking boarding = TestBookings.of("c1", "p1", "s1", ServiceType.BOARDING, Instant.now());
        assertThat(StatusFlow.stepsFor(boarding, names::get)).containsExactly(
                ServiceStatus.WAITING, ServiceStatus.BOARDING, ServiceStatus.COMPLETED);
    }

    @Test
    void bathOnlyBookingGoesFromBathingToCompleted() {
        Booking bathOnly = TestBookings.of("c1", "p1", "s1", ServiceType.GROOMING, Instant.now());
        bathOnly.items.get(0).serviceId = "svc-bath";
        when(bookings.findById("b1")).thenReturn(Optional.of(bathOnly));
        currentIs(ServiceStatus.BATHING);
        assertThatThrownBy(() -> service.updateStatus("b1", ServiceStatus.GROOMING))
                .isInstanceOf(ResponseStatusException.class);
        service.updateStatus("b1", ServiceStatus.COMPLETED);
        verify(chat).startGracePeriod("b1");
    }

    @Test
    void checkInOpensChatRoom() {
        currentIs(null);
        service.updateStatus("b1", ServiceStatus.WAITING);
        verify(chat).openRoom("b1");
        verify(chat).postSystemMessage("b1", MessageType.STATUS_UPDATE, "อัปเดตสถานะ: รอดำเนินการ", null);
    }

    @Test
    void rejectsSkippingAStep() {
        currentIs(ServiceStatus.WAITING);
        assertThatThrownBy(() -> service.updateStatus("b1", ServiceStatus.COMPLETED))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining(ServiceStatusService.SKIP_STEP_MESSAGE);
    }

    @Test
    void completingStartsGracePeriod() {
        currentIs(ServiceStatus.GROOMING);
        service.updateStatus("b1", ServiceStatus.COMPLETED);
        verify(chat).startGracePeriod("b1");
    }

    @Test
    void cannotChangeAfterCompleted() {
        currentIs(ServiceStatus.COMPLETED);
        assertThatThrownBy(() -> service.updateStatus("b1", ServiceStatus.WAITING))
                .isInstanceOf(ResponseStatusException.class);
    }
}
