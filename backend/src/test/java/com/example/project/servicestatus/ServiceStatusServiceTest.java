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
//import com.example.project.booking.Booking;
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
