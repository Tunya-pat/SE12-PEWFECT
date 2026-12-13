package com.example.project.booking;

import com.example.project.account.repository.UserRepository;
import com.example.project.external.booking.BookingGateway;
import com.example.project.external.booking.BookingInfo;
import com.example.project.mock.MockBookingGateway;
import com.example.project.placeholder.PetProfileRepository;
import com.example.project.shop.RoomType;
import com.example.project.shop.RoomTypeRepository;
import com.example.project.shop.ServiceOffering;
import com.example.project.shop.ServiceOfferingRepository;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

@Primary
@Component
public class BookingPaymentGateway implements BookingGateway {
    private static final ZoneId BANGKOK = ZoneId.of("Asia/Bangkok");
    private final BookingRepository bookings;
    private final UserRepository users;
    private final PetProfileRepository pets;
    private final ServiceOfferingRepository offerings;
    private final RoomTypeRepository rooms;
    private final MockBookingGateway demo;

    public BookingPaymentGateway(BookingRepository bookings, UserRepository users, PetProfileRepository pets,
                                 ServiceOfferingRepository offerings, RoomTypeRepository rooms, MockBookingGateway demo) {
        this.bookings = bookings;
        this.users = users;
        this.pets = pets;
        this.offerings = offerings;
        this.rooms = rooms;
        this.demo = demo;
    }

    @Override
    public Optional<BookingInfo> findById(String id) {
        return bookings.findById(id).map(this::fromBooking).or(() -> demo.findById(id));
    }

    @Override
    public List<BookingInfo> findByShopId(String id) {
        return Stream.concat(bookings.findByShopId(id).stream().map(this::fromBooking),
                demo.findByShopId(id).stream()).toList();
    }

    @Override
    public List<BookingInfo> findByCustomerId(String id) {
        return Stream.concat(bookings.findByUserIdOrderByCreatedAtDesc(id).stream().map(this::fromBooking),
                demo.findByCustomerId(id).stream()).toList();
    }

    private BookingInfo fromBooking(Booking booking) {
        var customer = booking.userId == null ? null : users.findById(booking.userId).orElse(null);
        var pet = booking.getPetId() == null ? null : pets.findById(booking.getPetId()).orElse(null);
        var bookedAt = booking.getBookedFor();
        String status = switch (booking.status) {
            case PENDING -> "PENDING_PAYMENT";
            case REJECTED, CANCELLED -> "CANCELLED";
            default -> booking.status.name();
        };
        return new BookingInfo(booking.id, booking.userId, booking.shopId, customer == null ? booking.userId : customer.fullName(),
                customer == null ? null : customer.phone(), pet == null ? null : pet.getName(),
                pet == null ? null : pet.getSpecies(), serviceNames(booking.items),
                bookedAt == null ? null : LocalDateTime.ofInstant(bookedAt, BANGKOK), status,
                booking.totalPrice == null ? BigDecimal.ZERO : booking.totalPrice);
    }

    private String serviceNames(List<BookingItem> items) {
        return items.stream().map(item -> {
            if (item.serviceId != null) return offerings.findById(item.serviceId).map(ServiceOffering::getName).orElse(item.serviceId);
            if (item.roomTypeId != null) return rooms.findById(item.roomTypeId).map(RoomType::getName).orElse(item.roomTypeId);
            return item.bookingType;
        }).filter(java.util.Objects::nonNull).distinct().collect(java.util.stream.Collectors.joining(", "));
    }
}
