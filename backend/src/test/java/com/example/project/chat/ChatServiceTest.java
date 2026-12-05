package com.example.project.chat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;
import com.example.project.placeholder.Booking;
import com.example.project.placeholder.BookingRepository;
import com.example.project.placeholder.ServiceType;
import com.example.project.placeholder.User;
import com.example.project.placeholder.UserRepository;
import com.example.project.placeholder.UserRole;

class ChatServiceTest {
    private ChatRoomRepository rooms;
    private ChatMessageRepository messages;
    private ChatService service;
    private ChatRoom room;

    @BeforeEach
    void setUp() {
        rooms = mock(ChatRoomRepository.class);
        messages = mock(ChatMessageRepository.class);
        BookingRepository bookings = mock(BookingRepository.class);
        UserRepository users = mock(UserRepository.class);
        service = new ChatService(rooms, messages, bookings, users);

        room = new ChatRoom("b1", Instant.now());
        ReflectionTestUtils.setField(room, "id", "r1");
        when(rooms.findById("r1")).thenReturn(Optional.of(room));
        when(bookings.findById("b1")).thenReturn(Optional.of(new Booking("c1", "p1", "s1", ServiceType.BOARDING, Instant.now())));
        User customer = new User("ลูกค้า", UserRole.CUSTOMER, null);
        ReflectionTestUtils.setField(customer, "id", "c1");
        User stranger = new User("คนอื่น", UserRole.CUSTOMER, null);
        ReflectionTestUtils.setField(stranger, "id", "x1");
        when(users.findById("c1")).thenReturn(Optional.of(customer));
        when(users.findById("x1")).thenReturn(Optional.of(stranger));
        when(messages.save(any())).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    void customerOfTheBookingCanSend() {
        ChatMessage sent = service.send("r1", "c1", "  สวัสดีค่ะ  ");
        assertThat(sent.getSenderType()).isEqualTo(SenderType.CUSTOMER);
        assertThat(sent.getContent()).isEqualTo("สวัสดีค่ะ");
    }

    @Test
    void otherCustomersCannotSend() {
        assertThatThrownBy(() -> service.send("r1", "x1", "hi")).isInstanceOf(ResponseStatusException.class);
    }

    @Test
    void blocksSpam() {
        when(messages.countByRoomIdAndSenderIdAndCreatedAtAfter(eq("r1"), eq("c1"), any())).thenReturn(5L);
        assertThatThrownBy(() -> service.send("r1", "c1", "hi"))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("คุณส่งข้อความเร็วเกินไป");
    }

    @Test
    void expiredRoomIsClosedAndMessagesDeleted() {
        room.startGracePeriod(Instant.now().minusSeconds(1));
        assertThatThrownBy(() -> service.send("r1", "c1", "hi")).isInstanceOf(ResponseStatusException.class);
        assertThat(room.getStatus()).isEqualTo(ChatRoomStatus.CLOSED);
        verify(messages).deleteByRoomId("r1");
    }
}
