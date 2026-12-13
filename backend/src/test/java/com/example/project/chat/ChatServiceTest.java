package com.example.project.chat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;
import com.example.project.TestBookings;
import com.example.project.booking.Booking;
import com.example.project.booking.BookingRepository;
import com.example.project.placeholder.PetProfile;
import com.example.project.placeholder.PetProfileRepository;
import com.example.project.placeholder.Shop;
import com.example.project.placeholder.DemoShopRepository;
import com.example.project.placeholder.ServiceType;
import com.example.project.placeholder.User;
import com.example.project.placeholder.DemoUserRepository;
import com.example.project.placeholder.UserRole;

class ChatServiceTest {
    private ChatRoomRepository rooms;
    private ChatMessageRepository messages;
    private ChatService service;
    private ChatRoom room;
    private BookingRepository bookings;

    @BeforeEach
    void setUp() {
        rooms = mock(ChatRoomRepository.class);
        messages = mock(ChatMessageRepository.class);
        BookingRepository bookings = mock(BookingRepository.class);
        DemoUserRepository users = mock(DemoUserRepository.class);
        DemoShopRepository shops = mock(DemoShopRepository.class);
        PetProfileRepository pets = mock(PetProfileRepository.class);
        service = new ChatService(rooms, messages, bookings, users, shops, pets);
        when(shops.findById("s1")).thenReturn(Optional.of(new Shop("ร้านทดสอบ")));
        when(pets.findById("p1")).thenReturn(Optional.of(new PetProfile("ส้มโอ", "แมว", "c1")));
        this.bookings = bookings;

        room = new ChatRoom("b1", Instant.now());
        ReflectionTestUtils.setField(room, "id", "r1");
        when(rooms.findById("r1")).thenReturn(Optional.of(room));
        when(bookings.findById("b1")).thenReturn(Optional.of(TestBookings.of("c1", "p1", "s1", ServiceType.BOARDING, Instant.now())));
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
    void customerCanSendPhotoWithoutCaption() {
        ChatMessage sent = service.sendMedia("r1", "c1", "/api/media/a.jpg", null);
        assertThat(sent.getMessageType()).isEqualTo(MessageType.IMAGE);
        assertThat(sent.getMediaUrl()).isEqualTo("/api/media/a.jpg");
        assertThat(sent.getContent()).isEmpty();
        assertThat(service.sendMedia("r1", "c1", "/api/media/b.mp4", "วิดีโอ").getMessageType()).isEqualTo(MessageType.VIDEO);
    }

    @Test
    void otherCustomersCannotSendPhotos() {
        assertThatThrownBy(() -> service.sendMedia("r1", "x1", "/api/media/a.jpg", "")).isInstanceOf(ResponseStatusException.class);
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

    @Test
    void inboxShowsShopNameLastMessageAndUnreadForCustomer() {
        Booking booking = TestBookings.of("c1", "p1", "s1", ServiceType.BOARDING, Instant.now());
        ReflectionTestUtils.setField(booking, "id", "b1");
        when(bookings.findByUserId("c1")).thenReturn(List.of(booking));
        when(rooms.findByBookingIdIn(any())).thenReturn(List.of(room));
        ChatMessage last = new ChatMessage("r1", "s1u", SenderType.STAFF, MessageType.TEXT, "น้องกินข้าวแล้วค่ะ", null, Instant.now());
        when(messages.findFirstByRoomIdOrderByCreatedAtDesc("r1")).thenReturn(Optional.of(last));
        when(messages.countByRoomIdAndIsReadFalseAndSenderIdNot("r1", "c1")).thenReturn(2L);

        List<ChatInboxItem> inbox = service.inbox("c1");

        assertThat(inbox).hasSize(1);
        ChatInboxItem item = inbox.get(0);
        assertThat(item.title()).isEqualTo("ร้านทดสอบ");
        assertThat(item.subtitle()).startsWith("ส้มโอ");
        assertThat(item.lastMessage()).isEqualTo("น้องกินข้าวแล้วค่ะ");
        assertThat(item.lastFromMe()).isFalse();
        assertThat(item.unreadCount()).isEqualTo(2);
    }
}
