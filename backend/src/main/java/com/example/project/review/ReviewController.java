package com.example.project.review;

import java.util.List;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import com.example.project.review.ReviewViews.BookingReviewState;
import com.example.project.review.ReviewViews.ReplyView;
import com.example.project.review.ReviewViews.ReviewPosted;
import com.example.project.review.ReviewViews.ReviewView;

@RestController
@RequestMapping("/api")
public class ReviewController {
    private final ReviewService service;

    public ReviewController(ReviewService service) { this.service = service; }

    /** สถานะรีวิวของการจอง: บริการเสร็จหรือยัง, รีวิวที่เขียนแล้ว (ถ้ามี) และคะแนนเฉลี่ยร้าน */
    @GetMapping("/bookings/{bookingId}/review")
    public BookingReviewState state(@PathVariable String bookingId) {
        return service.stateFor(bookingId);
    }

    /** เจ้าของสัตว์เลี้ยงเขียนรีวิว + ให้คะแนนร้าน */
    @PostMapping("/bookings/{bookingId}/review")
    public ReviewPosted write(@PathVariable String bookingId, @Valid @RequestBody WriteReview request) {
        return service.writeReview(bookingId, request.customerId(), request.rating(), request.comment());
    }

    /** เขียนรีวิวพร้อมรูป: multipart/form-data = customerId, rating, comment (ไม่บังคับ), photos (0–3 ไฟล์ ไม่บังคับ) */
    @PostMapping(value = "/bookings/{bookingId}/review", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ReviewPosted writeWithPhotos(@PathVariable String bookingId,
                                        @RequestParam String customerId,
                                        @RequestParam Integer rating,
                                        @RequestParam(required = false) String comment,
                                        @RequestParam(required = false) List<MultipartFile> photos) {
        return service.writeReview(bookingId, customerId, rating, comment, photos);
    }

    /** ลูกค้าแก้รีวิว (ภายใน 7 วัน): multipart = customerId, rating, comment, keepPhotos (รูปเดิมที่เก็บไว้), photos (รูปใหม่) */
    @PutMapping(value = "/bookings/{bookingId}/review", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ReviewPosted edit(@PathVariable String bookingId,
                             @RequestParam String customerId,
                             @RequestParam Integer rating,
                             @RequestParam(required = false) String comment,
                             @RequestParam(required = false) List<String> keepPhotos,
                             @RequestParam(required = false) List<MultipartFile> photos) {
        return service.editReview(bookingId, customerId, rating, comment, keepPhotos, photos);
    }

    /** ร้านแก้คำตอบรีวิว */
    @PutMapping("/reviews/{reviewId}/reply")
    public ReplyView editReply(@PathVariable String reviewId, @Valid @RequestBody WriteReply request) {
        return service.editReply(reviewId, request.staffId(), request.message());
    }

    @GetMapping("/shops/{shopId}/reviews")
    public List<ReviewView> shopReviews(@PathVariable String shopId) {
        return service.shopReviews(shopId);
    }

    @GetMapping("/shops/{shopId}/rating")
    public ShopRating shopRating(@PathVariable String shopId) {
        return service.shopRating(shopId);
    }

    /** พนักงานร้านตอบกลับรีวิว แล้วระบบแจ้งเตือนเจ้าของสัตว์เลี้ยง */
    @PostMapping("/reviews/{reviewId}/reply")
    public ReplyView reply(@PathVariable String reviewId, @Valid @RequestBody WriteReply request) {
        return service.reply(reviewId, request.staffId(), request.message());
    }

    // PLACEHOLDER: ยังไม่มีระบบ login จึงรับ customerId / staffId จาก body เหมือนระบบแชท เมื่อมี login ให้ดึงจากผู้ใช้ที่เข้าสู่ระบบแทน
    public record WriteReview(@NotBlank String customerId, @NotNull Integer rating, String comment) {}

    public record WriteReply(@NotBlank String staffId, String message) {}
}
