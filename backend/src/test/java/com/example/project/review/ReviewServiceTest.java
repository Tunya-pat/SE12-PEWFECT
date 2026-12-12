package com.example.project.review;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.web.server.ResponseStatusException;
import com.example.project.TestBookings;
import com.example.project.booking.Booking;
import com.example.project.booking.BookingRepository;
import com.example.project.booking.BookingStatus;
import com.example.project.booking.Notification;
import com.example.project.booking.NotificationRepository;
import com.example.project.placeholder.DemoShopRepository;
import com.example.project.placeholder.DemoUserRepository;
import com.example.project.placeholder.PetProfileRepository;
import com.example.project.placeholder.ServiceType;
import com.example.project.placeholder.User;
import com.example.project.placeholder.UserRole;
import com.example.project.review.ReviewViews.ReviewPosted;
import com.example.project.servicestatus.ServiceStatus;
import com.example.project.servicestatus.ServiceStatusService;

class ReviewServiceTest {
    private ReviewRepository reviews;
    private ReviewReplyRepository replies;
    private ShopRatingRepository ratings;
    private ServiceStatusService status;
    private NotificationRepository notifications;
    private DemoUserRepository users;
    private ReviewService service;
    private Booking booking;

    @BeforeEach
    void setUp() {
        reviews = mock(ReviewRepository.class);
        replies = mock(ReviewReplyRepository.class);
        ratings = mock(ShopRatingRepository.class);
        status = mock(ServiceStatusService.class);
        notifications = mock(NotificationRepository.class);
        users = mock(DemoUserRepository.class);
        service = new ReviewService(reviews, replies, mock(ContentReportRepository.class), ratings, status, mock(BookingRepository.class), notifications,
                users, mock(DemoShopRepository.class), mock(PetProfileRepository.class));

        booking = TestBookings.of("c1", "p1", "s1", ServiceType.GROOMING, Instant.now());
        booking.id = "b1";
        when(status.requireBooking("b1")).thenReturn(booking);
        when(reviews.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(ratings.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(replies.save(any())).thenAnswer(inv -> inv.getArgument(0));
    }

    private void serviceStatusIs(ServiceStatus s) {
        when(status.currentStatus("b1")).thenReturn(Optional.ofNullable(s));
    }

    @Test
    void cannotReviewBeforeServiceIsCompleted() {
        serviceStatusIs(ServiceStatus.BATHING);
        assertThatThrownBy(() -> service.writeReview("b1", "c1", 5, "ดีมาก"))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining(ReviewService.NOT_COMPLETED_MESSAGE);
        verify(reviews, never()).save(any());
    }

    @Test
    void bookingStatusCompletedAlsoAllowsReview() {
        serviceStatusIs(null);
        booking.status = BookingStatus.COMPLETED;
        when(reviews.findByShopId("s1")).thenReturn(List.of(new Review("b1", "s1", "c1", 4, "", Instant.now())));
        assertThat(service.writeReview("b1", "c1", 4, "").review().rating()).isEqualTo(4);
    }

    @Test
    void cannotReviewTwice() {
        serviceStatusIs(ServiceStatus.COMPLETED);
        when(reviews.existsByBookingId("b1")).thenReturn(true);
        assertThatThrownBy(() -> service.writeReview("b1", "c1", 5, "ดีมาก"))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining(ReviewService.ALREADY_REVIEWED_MESSAGE);
        verify(reviews, never()).save(any());
    }

    @Test
    void onlyTheBookingOwnerCanReview() {
        serviceStatusIs(ServiceStatus.COMPLETED);
        assertThatThrownBy(() -> service.writeReview("b1", "someone-else", 5, ""))
                .isInstanceOf(ResponseStatusException.class);
    }

    @Test
    void ratingMustBeOneToFive() {
        serviceStatusIs(ServiceStatus.COMPLETED);
        assertThatThrownBy(() -> service.writeReview("b1", "c1", 0, "")).isInstanceOf(ResponseStatusException.class);
        assertThatThrownBy(() -> service.writeReview("b1", "c1", 6, "")).isInstanceOf(ResponseStatusException.class);
        assertThatThrownBy(() -> service.writeReview("b1", "c1", null, "")).isInstanceOf(ResponseStatusException.class);
    }

    @Test
    void savingAReviewRecalculatesShopAverage() {
        serviceStatusIs(ServiceStatus.COMPLETED);
        when(reviews.findByShopId("s1")).thenReturn(List.of(
                new Review("old1", "s1", "x", 5, "", Instant.now()),
                new Review("old2", "s1", "y", 4, "", Instant.now()),
                new Review("b1", "s1", "c1", 4, "", Instant.now())));

        ReviewPosted posted = service.writeReview("b1", "c1", 4, "  สะอาด บริการดี  ");

        assertThat(posted.review().comment()).isEqualTo("สะอาด บริการดี");
        assertThat(posted.shopRating().getAverageRating()).isEqualTo(4.3);
        assertThat(posted.shopRating().getReviewCount()).isEqualTo(3);
        verify(ratings).save(any(ShopRating.class));
    }

    @Test
    void hiddenReviewsDoNotCountInShopAverage() {
        Review hidden = new Review("b9", "s1", "x", 1, "", Instant.now());
        hidden.setVisibility(ContentVisibility.HIDDEN);
        when(reviews.findByShopId("s1")).thenReturn(List.of(hidden, new Review("b1", "s1", "c1", 5, "", Instant.now())));
        ShopRating rating = service.recalculateShopRating("s1");
        assertThat(rating.getAverageRating()).isEqualTo(5.0);
        assertThat(rating.getReviewCount()).isEqualTo(1);
    }

    @Test
    void staffReplyIsSavedAndOwnerIsNotified() {
        when(reviews.findById("r1")).thenReturn(Optional.of(new Review("b1", "s1", "c1", 5, "", Instant.now())));
        when(users.findById("st1")).thenReturn(Optional.of(new User("พนักงาน", UserRole.STAFF, "s1")));

        service.reply("r1", "st1", "ขอบคุณมากครับ");

        verify(replies).save(any(ReviewReply.class));
        ArgumentCaptor<Notification> sent = ArgumentCaptor.forClass(Notification.class);
        verify(notifications).save(sent.capture());
        assertThat(sent.getValue().userId).isEqualTo("c1");
        assertThat(sent.getValue().message).contains("ขอบคุณมากครับ");
    }

    @Test
    void staffOfAnotherShopCannotReply() {
        when(reviews.findById("r1")).thenReturn(Optional.of(new Review("b1", "s1", "c1", 5, "", Instant.now())));
        when(users.findById("st2")).thenReturn(Optional.of(new User("พนักงานร้านอื่น", UserRole.STAFF, "s2")));
        assertThatThrownBy(() -> service.reply("r1", "st2", "สวัสดี")).isInstanceOf(ResponseStatusException.class);
        verify(notifications, never()).save(any());
    }

    @Test
    void cannotReplyTwice() {
        when(reviews.findById("r1")).thenReturn(Optional.of(new Review("b1", "s1", "c1", 5, "", Instant.now())));
        when(users.findById("st1")).thenReturn(Optional.of(new User("พนักงาน", UserRole.STAFF, "s1")));
        when(replies.existsByReviewId("r1")).thenReturn(true);
        assertThatThrownBy(() -> service.reply("r1", "st1", "ขอบคุณครับ"))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining(ReviewService.ALREADY_REPLIED_MESSAGE);
    }

    @Test
    void rejectsMoreThanThreePhotos() {
        serviceStatusIs(ServiceStatus.COMPLETED);
        var photo = new org.springframework.mock.web.MockMultipartFile("photos", "a.jpg", "image/jpeg", new byte[] {1});
        assertThatThrownBy(() -> service.writeReview("b1", "c1", 5, "", List.of(photo, photo, photo, photo)))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("สูงสุด 3 รูป");
    }

    @Test
    void rejectsVideoAsReviewPhoto() {
        serviceStatusIs(ServiceStatus.COMPLETED);
        var video = new org.springframework.mock.web.MockMultipartFile("photos", "a.mp4", "video/mp4", new byte[] {1});
        assertThatThrownBy(() -> service.writeReview("b1", "c1", 5, "", List.of(video)))
                .isInstanceOf(ResponseStatusException.class);
    }

    @Test
    void canEditOwnReviewWithinSevenDaysOnly() {
        Review fresh = new Review("b1", "s1", "c1", 3, "เฉย ๆ", Instant.now().minus(java.time.Duration.ofDays(2)));
        when(reviews.findByBookingId("b1")).thenReturn(Optional.of(fresh));
        when(reviews.findByShopId("s1")).thenReturn(List.of(fresh));
        assertThat(service.editReview("b1", "c1", 5, "ดีขึ้นมาก", List.of(), List.of()).review().rating()).isEqualTo(5);
        assertThat(fresh.getEditedAt()).isNotNull();

        assertThatThrownBy(() -> service.editReview("b1", "someone-else", 5, "", List.of(), List.of()))
                .isInstanceOf(ResponseStatusException.class);

        Review old = new Review("b1", "s1", "c1", 3, "", Instant.now().minus(java.time.Duration.ofDays(8)));
        when(reviews.findByBookingId("b1")).thenReturn(Optional.of(old));
        assertThatThrownBy(() -> service.editReview("b1", "c1", 5, "", List.of(), List.of()))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("7 วัน");
    }
}
