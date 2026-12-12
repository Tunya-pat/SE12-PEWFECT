package com.example.project.servicestatus;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import com.example.project.chat.ChatLiveEvents;
import com.example.project.chat.ChatService;
import com.example.project.chat.MessageType;
// PLACEHOLDER: 4 import ด้านล่างเปลี่ยนเป็นคลาสจริงของทีม booking / user / pet / shop เมื่อรวมโค้ด
import com.example.project.booking.Booking;
import com.example.project.booking.BookingRepository;
import com.example.project.placeholder.PetProfileRepository;
import com.example.project.placeholder.DemoShopRepository;
import com.example.project.placeholder.DemoUserRepository;
import com.example.project.shop.ServiceOffering;
import com.example.project.shop.ServiceOfferingRepository;

@Service
public class ServiceStatusService {
    static final String SKIP_STEP_MESSAGE = "ไม่สามารถข้ามขั้นตอนการบริการได้ กรุณาดำเนินการตามลำดับที่กำหนด";

    private final ServiceStatusLogRepository logs;
    private final BookingRepository bookings;
    private final PetProfileRepository pets;
    private final DemoShopRepository shops;
    private final DemoUserRepository users;
    private final ChatService chat;
    private ChatLiveEvents live;                 // ไม่มีในเทส
    private ServiceOfferingRepository offerings; // ไม่มีในเทส (ใช้ขั้นตอนแบบเดิม)

    public ServiceStatusService(ServiceStatusLogRepository logs, BookingRepository bookings, PetProfileRepository pets,
                                DemoShopRepository shops, DemoUserRepository users, ChatService chat) {
        this.logs = logs;
        this.bookings = bookings;
        this.pets = pets;
        this.shops = shops;
        this.users = users;
        this.chat = chat;
    }

    @Autowired(required = false)
    void setLive(ChatLiveEvents live) { this.live = live; }

    @Autowired(required = false)
    void setOfferings(ServiceOfferingRepository offerings) { this.offerings = offerings; }

    /** ขั้นตอนสถานะของใบจองนี้ ตามบริการที่จองจริง (อาบน้ำอย่างเดียว / ตัดขนอย่างเดียว / ทั้งคู่ / ฝากเลี้ยง) */
    public List<ServiceStatus> stepsOf(Booking booking) {
        return StatusFlow.stepsFor(booking, serviceId -> offerings == null ? null
                : offerings.findById(serviceId).map(ServiceOffering::getName).orElse(null));
    }

    public Booking requireBooking(String bookingId) {
        return bookings.findById(bookingId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "ไม่พบรายการจองนี้"));
    }

    public Optional<ServiceStatus> currentStatus(String bookingId) {
        return logs.findFirstByBookingIdOrderByUpdatedAtDesc(bookingId).map(ServiceStatusLog::getStatusName);
    }

    /** รายการจองสำหรับลูกค้า (customerId) หรือร้าน (shopId) ถ้าไม่ส่งทั้งคู่จะได้ทั้งหมด */
    public List<BookingSummary> summaries(String customerId, String shopId) {
        List<Booking> list = customerId != null ? bookings.findByUserId(customerId)
                : shopId != null ? bookings.findByShopId(shopId)
                : bookings.findAll();
        return list.stream()
                .sorted(Comparator.comparing(Booking::getBookedFor, Comparator.nullsLast(Comparator.reverseOrder())))
                .map(this::toSummary)
                .toList();
    }

    public BookingSummary summary(String bookingId) {
        return toSummary(requireBooking(bookingId));
    }

    public List<ServiceStatusLog> history(String bookingId) {
        requireBooking(bookingId);
        return logs.findByBookingIdOrderByUpdatedAtAsc(bookingId);
    }

    /** U1 Update Service Status: บันทึกสถานะใหม่ได้เฉพาะ "ขั้นถัดไป" เท่านั้น */
    public ServiceStatusLog updateStatus(String bookingId, ServiceStatus requested) {
        Booking booking = requireBooking(bookingId);
        ServiceStatus current = currentStatus(bookingId).orElse(null);
        if (current == ServiceStatus.COMPLETED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "บริการนี้เสร็จสิ้นแล้ว ไม่สามารถเปลี่ยนสถานะได้");
        }
        ServiceStatus expected = StatusFlow.next(stepsOf(booking), current);
        if (requested != expected) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, SKIP_STEP_MESSAGE);
        }

        ServiceStatusLog saved = logs.save(new ServiceStatusLog(bookingId, requested, Instant.now()));

        if (requested == ServiceStatus.WAITING) {
            chat.openRoom(bookingId); // เปิดห้องแชทเมื่อเช็คอิน
        }
        // แจ้งเตือนในห้องแชท (แทนการแจ้งเตือน Line ซึ่งยังไม่ได้ทำ)
        chat.postSystemMessage(bookingId, MessageType.STATUS_UPDATE, "อัปเดตสถานะ: " + requested.getLabel(), null);
        if (requested == ServiceStatus.COMPLETED) {
            chat.startGracePeriod(bookingId); // คุยต่อได้อีก 1 วันแล้วปิดห้อง
        }
        if (live != null) live.bookingChanged(bookingId); // หน้าลูกค้า/ร้านที่เปิดอยู่อัปเดตทันทีโดยไม่ต้องรีเฟรช
        return saved;
    }

    private BookingSummary toSummary(Booking b) {
        Optional<ServiceStatusLog> latest = logs.findFirstByBookingIdOrderByUpdatedAtDesc(b.getId());
        ServiceStatus current = latest.map(ServiceStatusLog::getStatusName).orElse(null);
        List<ServiceStatus> steps = stepsOf(b);
        ServiceStatus next = StatusFlow.next(steps, current);
        var pet = pets.findById(b.getPetId());
        return new BookingSummary(
                b.getId(),
                b.getServiceType() == null ? null : b.getServiceType().name(),
                StatusFlow.serviceLabel(steps),
                b.status == null ? null : b.status.name(),
                pet.map(p -> p.getName()).orElse("-"),
                pet.map(p -> p.getSpecies()).orElse(null),
                b.getCustomerId(),
                users.findById(b.getCustomerId()).map(u -> u.getName()).orElse("-"),
                b.getShopId(),
                shops.findById(b.getShopId()).map(s -> s.getName()).orElse("-"),
                b.getBookedFor(),
                current,
                current == null ? "ยังไม่เช็คอิน" : current.getLabel(),
                latest.map(ServiceStatusLog::getUpdatedAt).orElse(null),
                next,
                next == null ? null : next.getLabel(),
                steps.stream()
                        .map(s -> new BookingSummary.StepView(s, s.getLabel())).toList());
    }
}
