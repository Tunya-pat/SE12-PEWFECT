package com.example.project.review;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import com.example.project.TestBookings;
import com.example.project.booking.Booking;
import com.example.project.booking.BookingRepository;
import com.example.project.booking.NotificationRepository;
import com.example.project.placeholder.DemoShopRepository;
import com.example.project.placeholder.DemoUserRepository;
import com.example.project.placeholder.PetProfileRepository;
import com.example.project.placeholder.ServiceType;
import com.example.project.placeholder.User;
import com.example.project.placeholder.UserRole;

class ContentReportServiceTest {
    private ContentReportRepository reports;
    private ReviewRepository reviews;
    private PetEvaluationRepository evaluations;
    private ReviewService reviewService;
    private NotificationRepository notifications;
    private ContentReportService service;
    private Review review;
    private PetEvaluation evaluation;

    @BeforeEach
    void setUp() {
        reports = mock(ContentReportRepository.class);
        reviews = mock(ReviewRepository.class);
        evaluations = mock(PetEvaluationRepository.class);
        reviewService = mock(ReviewService.class);
        notifications = mock(NotificationRepository.class);
        BookingRepository bookings = mock(BookingRepository.class);
        service = new ContentReportService(reports, reviews, evaluations, reviewService, bookings, notifications,
                mock(DemoUserRepository.class), mock(DemoShopRepository.class), mock(PetProfileRepository.class));

        Booking booking = TestBookings.of("c1", "p1", "s1", ServiceType.GROOMING, Instant.now());
        booking.id = "b1";
        when(bookings.findById("b1")).thenReturn(Optional.of(booking));
        review = new Review("b1", "s1", "c1", 1, "แย่มาก", Instant.now());
        evaluation = new PetEvaluation("b1", "p1", "s1", "st1", 1, 1, 1, "ดุมาก", Instant.now());
        when(reviews.findById("r1")).thenReturn(Optional.of(review));
        when(evaluations.findById("e1")).thenReturn(Optional.of(evaluation));
        when(reviewService.requireStaffOf("s1", "st1")).thenReturn(new User("พนักงาน", UserRole.STAFF, "s1"));
        when(reports.save(any())).thenAnswer(inv -> inv.getArgument(0));
    }

    private ContentReport pendingReport(ReportTarget type, String targetId, String reporter) {
        ContentReport report = new ContentReport(type, targetId, "b1", "s1", reporter, "ถ้อยคำไม่เหมาะสม", "", Instant.now());
        when(reports.findById("rep1")).thenReturn(Optional.of(report));
        return report;
    }

    @Test
    void shopStaffCanReportAReview() {
        ContentReport saved = service.reportReview("r1", "st1", "ถ้อยคำหยาบคายหรือดูหมิ่น", "");
        assertThat(saved.getTargetType()).isEqualTo(ReportTarget.REVIEW);
        assertThat(saved.getStatus()).isEqualTo(ReportStatus.PENDING);
    }

    @Test
    void sameTargetCannotBeReportedTwiceWhilePending() {
        when(reports.existsByTargetTypeAndTargetIdAndStatus(ReportTarget.REVIEW, "r1", ReportStatus.PENDING)).thenReturn(true);
        assertThatThrownBy(() -> service.reportReview("r1", "st1", "สแปม", ""))
                .hasMessageContaining(ContentReportService.ALREADY_REPORTED_MESSAGE);
    }

    @Test
    void reasonIsRequiredAndOtherNeedsDetail() {
        assertThatThrownBy(() -> service.reportReview("r1", "st1", " ", "")).isInstanceOf(ResponseStatusException.class);
        assertThatThrownBy(() -> service.reportReview("r1", "st1", ContentReportService.OTHER_REASON, ""))
                .isInstanceOf(ResponseStatusException.class);
        verify(reports, never()).save(any());
    }

    @Test
    void onlyTheBookingOwnerCanReportAnEvaluation() {
        assertThatThrownBy(() -> service.reportEvaluation("e1", "someone-else", "คะแนนไม่ตรงกับความจริง", ""))
                .isInstanceOf(ResponseStatusException.class);
        assertThat(service.reportEvaluation("e1", "c1", "คะแนนไม่ตรงกับความจริง", "").getTargetType())
                .isEqualTo(ReportTarget.EVALUATION);
    }

    @Test
    void hidingAReviewRecalculatesShopRatingAndNotifiesBothSides() {
        pendingReport(ReportTarget.REVIEW, "r1", "st1");
        service.decide("rep1", ReportStatus.HIDDEN, "ถ้อยคำหยาบ", "adm", "แอดมิน");
        assertThat(review.isVisible()).isFalse();
        assertThat(review.getVisibility()).isEqualTo(ContentVisibility.HIDDEN);
        verify(reviewService).recalculateShopRating("s1");
        verify(notifications, times(2)).save(any()); // ผู้รายงาน + ผู้เขียนรีวิว
    }

    @Test
    void keepingLeavesContentVisible() {
        pendingReport(ReportTarget.EVALUATION, "e1", "c1");
        service.decide("rep1", ReportStatus.KEPT, "", "adm", "แอดมิน");
        assertThat(evaluation.isVisible()).isTrue();
        verify(notifications, times(1)).save(any()); // แจ้งเฉพาะผู้รายงาน
    }

    @Test
    void removingAnEvaluationHidesItFromTheProfile() {
        pendingReport(ReportTarget.EVALUATION, "e1", "c1");
        service.decide("rep1", ReportStatus.REMOVED, "", "adm", "แอดมิน");
        assertThat(evaluation.getVisibility()).isEqualTo(ContentVisibility.REMOVED);
    }

    @Test
    void hiddenReviewCanBeRestored() {
        ContentReport report = pendingReport(ReportTarget.REVIEW, "r1", "st1");
        service.decide("rep1", ReportStatus.HIDDEN, "คำหยาบ", "adm", "แอดมิน");
        assertThat(review.isVisible()).isFalse();

        service.restore("rep1", "", "adm", "แอดมิน");

        assertThat(review.isVisible()).isTrue();
        assertThat(report.getStatus()).isEqualTo(ReportStatus.RESTORED);
        assertThat(report.getDecisionNote()).contains("คำหยาบ");
        verify(reviewService, times(2)).recalculateShopRating("s1"); // ตอนซ่อน + ตอนคืน
        verify(notifications, times(3)).save(any()); // ผู้รายงาน + ผู้เขียน (ซ่อน) + ผู้เขียน (คืน)
    }

    @Test
    void onlyHiddenItemsCanBeRestored() {
        pendingReport(ReportTarget.EVALUATION, "e1", "c1");
        assertThatThrownBy(() -> service.restore("rep1", "", "adm", "แอดมิน"))   // ยังไม่ตัดสิน
                .hasMessageContaining(ContentReportService.RESTORE_ONLY_HIDDEN_MESSAGE);
        service.decide("rep1", ReportStatus.REMOVED, "", "adm", "แอดมิน");
        assertThatThrownBy(() -> service.restore("rep1", "", "adm", "แอดมิน"))   // ลบแล้วคืนไม่ได้
                .hasMessageContaining(ContentReportService.RESTORE_ONLY_HIDDEN_MESSAGE);
        assertThat(evaluation.isVisible()).isFalse();
    }

    @Test
    void aReportCanOnlyBeDecidedOnce() {
        ContentReport report = pendingReport(ReportTarget.REVIEW, "r1", "st1");
        report.decide(ReportStatus.KEPT, "", "adm", "แอดมิน", Instant.now());
        assertThatThrownBy(() -> service.decide("rep1", ReportStatus.REMOVED, "", "adm", "แอดมิน"))
                .hasMessageContaining(ContentReportService.ALREADY_DECIDED_MESSAGE);
        assertThatThrownBy(() -> service.decide("rep1", ReportStatus.PENDING, "", "adm", "แอดมิน"))
                .isInstanceOf(ResponseStatusException.class);
    }
}
