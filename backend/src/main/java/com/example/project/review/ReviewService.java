package com.example.project.review;

import java.time.Instant;
import java.util.List;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import com.example.project.booking.Booking;
import com.example.project.booking.BookingRepository;
import com.example.project.booking.BookingStatus;
import com.example.project.booking.Notification;
import com.example.project.booking.NotificationRepository;
import com.example.project.review.ReviewViews.BookingReviewState;
import com.example.project.review.ReviewViews.ReplyView;
import com.example.project.review.ReviewViews.ReviewPosted;
import com.example.project.review.ReviewViews.ReviewView;
import com.example.project.servicestatus.ServiceStatus;
import com.example.project.servicestatus.ServiceStatusService;
// PLACEHOLDER: เปลี่ยนเป็นคลาสจริงของทีม user / pet / shop เมื่อรวมโค้ด
import com.example.project.placeholder.DemoShopRepository;
import com.example.project.placeholder.DemoUserRepository;
import com.example.project.placeholder.PetProfileRepository;
import com.example.project.placeholder.User;
import com.example.project.placeholder.UserRole;

/** ระบบรีวิวและให้คะแนนร้าน (Review) + การตอบกลับรีวิวของร้าน (Review_Reply) */
@Service
public class ReviewService {
    static final String NOT_COMPLETED_MESSAGE = "ยังไม่สามารถรีวิวได้ เนื่องจากการให้บริการยังไม่เสร็จสิ้น";
    static final String ALREADY_REVIEWED_MESSAGE = "คุณได้รีวิวการจองนี้ไปแล้ว";
    static final String ALREADY_REPLIED_MESSAGE = "ร้านได้ตอบกลับรีวิวนี้ไปแล้ว";
    static final int MAX_TEXT = 1000;

    private final ReviewRepository reviews;
    private final ReviewReplyRepository replies;
    private final ContentReportRepository reports;
    private final ShopRatingRepository ratings;
    private final ServiceStatusService status;
    private final BookingRepository bookings;
    private final NotificationRepository notifications;
    private final DemoUserRepository users;
    private final DemoShopRepository shops;
    private final PetProfileRepository pets;

    public ReviewService(ReviewRepository reviews, ReviewReplyRepository replies, ContentReportRepository reports,
                         ShopRatingRepository ratings,
                         ServiceStatusService status, BookingRepository bookings, NotificationRepository notifications,
                         DemoUserRepository users, DemoShopRepository shops, PetProfileRepository pets) {
        this.reviews = reviews;
        this.replies = replies;
        this.reports = reports;
        this.ratings = ratings;
        this.status = status;
        this.bookings = bookings;
        this.notifications = notifications;
        this.users = users;
        this.shops = shops;
        this.pets = pets;
    }

    /** การจองถือว่าเสร็จสิ้นเมื่อสถานะการจองเป็น COMPLETED หรือพนักงานอัปเดตสถานะบริการเป็น "เสร็จสิ้น" แล้ว */
    boolean isCompleted(Booking booking) {
        return booking.status == BookingStatus.COMPLETED
                || status.currentStatus(booking.getId()).orElse(null) == ServiceStatus.COMPLETED;
    }

    public BookingReviewState stateFor(String bookingId) {
        Booking booking = status.requireBooking(bookingId);
        ReviewView review = reviews.findByBookingId(bookingId).map(this::toView).orElse(null);
        return new BookingReviewState(bookingId, isCompleted(booking), review, shopRating(booking.getShopId()));
    }

    /** ขั้น 2–3.8: เจ้าของสัตว์เลี้ยงเขียนรีวิวและให้คะแนนร้าน */
    public ReviewPosted writeReview(String bookingId, String customerId, Integer rating, String comment) {
        Booking booking = status.requireBooking(bookingId);
        if (customerId == null || !customerId.equals(booking.getCustomerId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "รีวิวได้เฉพาะเจ้าของการจองนี้เท่านั้น");
        }
        if (rating == null || rating < 1 || rating > 5) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "กรุณาให้คะแนนร้าน 1–5 ดาว");
        }
        String text = comment == null ? "" : comment.trim();
        if (text.length() > MAX_TEXT) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "ข้อความรีวิวยาวเกิน " + MAX_TEXT + " ตัวอักษร");
        }
        // 3–3.2 ตรวจสถานะการจอง
        if (!isCompleted(booking)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, NOT_COMPLETED_MESSAGE);
        }
        // 3.3–3.4 ตรวจว่าเคยรีวิวแล้วหรือยัง
        if (reviews.existsByBookingId(bookingId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, ALREADY_REVIEWED_MESSAGE);
        }
        // 3.5 บันทึกรีวิว (unique index กันกรณีกดส่งซ้ำพร้อมกัน)
        Review saved;
        try {
            saved = reviews.save(new Review(bookingId, booking.getShopId(), customerId, rating, text, Instant.now()));
        } catch (DuplicateKeyException e) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, ALREADY_REVIEWED_MESSAGE);
        }
        // 3.6–3.7 คำนวณคะแนนเฉลี่ยของร้านใหม่
        ShopRating updated = recalculateShopRating(booking.getShopId());
        return new ReviewPosted(toView(saved), updated);
    }

    /** ดึงคะแนนทุกรีวิวของร้าน (ไม่นับรีวิวที่ผู้ดูแลซ่อน/ลบ) แล้วคำนวณค่าเฉลี่ย (ทศนิยม 1 ตำแหน่ง) เก็บลง shop_ratings */
    ShopRating recalculateShopRating(String shopId) {
        List<Review> list = reviews.findByShopId(shopId).stream().filter(Review::isVisible).toList();
        double average = list.stream().mapToInt(Review::getRating).average().orElse(0);
        return ratings.save(new ShopRating(shopId, Math.round(average * 10) / 10.0, list.size(), Instant.now()));
    }

    public ShopRating shopRating(String shopId) {
        return ratings.findById(shopId).orElseGet(() -> new ShopRating(shopId, 0, 0, null));
    }

    public List<ReviewView> shopReviews(String shopId) {
        return reviews.findByShopIdOrderByCreatedAtDesc(shopId).stream()
                .filter(Review::isVisible).map(this::toView).toList();
    }

    /** ขั้น 4–4.3: พนักงานร้านตอบกลับรีวิว แล้วแจ้งเตือนเจ้าของสัตว์เลี้ยง */
    public ReplyView reply(String reviewId, String staffId, String message) {
        Review review = reviews.findById(reviewId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "ไม่พบรีวิวนี้"));
        User staff = requireStaffOf(review.getShopId(), staffId);
        if (!review.isVisible()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "รีวิวนี้ถูกผู้ดูแลระบบซ่อนแล้ว จึงตอบกลับไม่ได้");
        }
        String text = message == null ? "" : message.trim();
        if (text.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "กรุณาพิมพ์ข้อความตอบกลับ");
        }
        if (text.length() > MAX_TEXT) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "ข้อความตอบกลับยาวเกิน " + MAX_TEXT + " ตัวอักษร");
        }
        if (replies.existsByReviewId(reviewId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, ALREADY_REPLIED_MESSAGE);
        }
        ReviewReply saved;
        try {
            saved = replies.save(new ReviewReply(reviewId, staff.getId(), text, Instant.now()));
        } catch (DuplicateKeyException e) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, ALREADY_REPLIED_MESSAGE);
        }
        // 4.2 แจ้งเตือนเจ้าของสัตว์เลี้ยง (ใช้ตาราง notifications ของระบบจอง)
        String shopName = shops.findById(review.getShopId()).map(s -> s.getName()).orElse("ร้าน");
        notifications.save(new Notification(review.getCustomerId(), review.getBookingId(),
                shopName + " ตอบกลับรีวิวของคุณแล้ว: " + preview(text)));
        return toReplyView(saved);
    }

    /** พนักงานต้องมีอยู่จริง เป็นบทบาท STAFF และสังกัดร้านเดียวกับรายการ */
    User requireStaffOf(String shopId, String staffId) {
        User staff = staffId == null ? null : users.findById(staffId).orElse(null);
        if (staff == null || staff.getRole() != UserRole.STAFF || !shopId.equals(staff.getShopId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "ตอบกลับได้เฉพาะพนักงานของร้านที่ถูกรีวิว");
        }
        return staff;
    }

    private static String preview(String text) {
        return text.length() <= 80 ? text : text.substring(0, 80) + "…";
    }

    ReviewView toView(Review r) {
        ReplyView reply = replies.findByReviewId(r.getId()).map(this::toReplyView).orElse(null);
        String petName = bookings.findById(r.getBookingId())
                .map(Booking::getPetId).flatMap(pets::findById).map(p -> p.getName()).orElse(null);
        return new ReviewView(r.getId(), r.getBookingId(), r.getShopId(), r.getCustomerId(),
                users.findById(r.getCustomerId()).map(User::getName).orElse("ลูกค้า"),
                petName, r.getRating(), r.getComment(), r.getCreatedAt(), reply,
                r.getVisibility(), r.getVisibility().getLabel(),
                reports.existsByTargetTypeAndTargetIdAndStatus(ReportTarget.REVIEW, r.getId(), ReportStatus.PENDING));
    }

    private ReplyView toReplyView(ReviewReply reply) {
        return new ReplyView(reply.getId(), reply.getStaffId(),
                users.findById(reply.getStaffId()).map(User::getName).orElse("พนักงานร้าน"),
                reply.getMessage(), reply.getCreatedAt());
    }
}
