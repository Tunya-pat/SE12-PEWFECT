package com.example.project.review;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import com.example.project.booking.Booking;
import com.example.project.booking.BookingRepository;
import com.example.project.booking.Notification;
import com.example.project.booking.NotificationRepository;
import com.example.project.review.ReviewViews.AdminReportView;
import com.example.project.review.ReviewViews.ReportCounts;
// PLACEHOLDER: เปลี่ยนเป็นคลาสจริงของทีม user / pet / shop เมื่อรวมโค้ด
import com.example.project.placeholder.DemoShopRepository;
import com.example.project.placeholder.DemoUserRepository;
import com.example.project.placeholder.PetProfileRepository;
import com.example.project.placeholder.User;

/**
 * รายงานรีวิว (ร้าน → ผู้ดูแล) และรายงานผลประเมินสัตว์เลี้ยง (เจ้าของ → ผู้ดูแล)
 * ผู้ดูแลระบบตัดสินได้ 3 แบบ: คงไว้ (ยกคำร้อง) / ซ่อนชั่วคราว / ลบ
 */
@Service
public class ContentReportService {
    static final String ALREADY_REPORTED_MESSAGE = "รายการนี้ถูกรายงานแล้ว และกำลังรอผู้ดูแลระบบตรวจสอบ";
    static final String ALREADY_DECIDED_MESSAGE = "รายงานนี้ได้รับการพิจารณาไปแล้ว";
    static final String RESTORE_ONLY_HIDDEN_MESSAGE = "คืนการแสดงผลได้เฉพาะรายการที่ถูกซ่อนชั่วคราว (รายการที่ลบแล้วคืนไม่ได้)";
    static final String OTHER_REASON = "อื่น ๆ";
    static final int MAX_REASON = 100;
    static final int MAX_DETAIL = 500;
    private static final Set<ReportStatus> DECISIONS = Set.of(ReportStatus.KEPT, ReportStatus.HIDDEN, ReportStatus.REMOVED);

    private final ContentReportRepository reports;
    private final ReviewRepository reviews;
    private final PetEvaluationRepository evaluations;
    private final ReviewService reviewService;
    private final BookingRepository bookings;
    private final NotificationRepository notifications;
    private final DemoUserRepository users;
    private final DemoShopRepository shops;
    private final PetProfileRepository pets;

    public ContentReportService(ContentReportRepository reports, ReviewRepository reviews, PetEvaluationRepository evaluations,
                                ReviewService reviewService, BookingRepository bookings, NotificationRepository notifications,
                                DemoUserRepository users, DemoShopRepository shops, PetProfileRepository pets) {
        this.reports = reports;
        this.reviews = reviews;
        this.evaluations = evaluations;
        this.reviewService = reviewService;
        this.bookings = bookings;
        this.notifications = notifications;
        this.users = users;
        this.shops = shops;
        this.pets = pets;
    }

    /** พนักงานร้านรายงานรีวิวของร้านตัวเองที่ไม่เหมาะสม */
    public ContentReport reportReview(String reviewId, String staffId, String reason, String detail) {
        Review review = reviews.findById(reviewId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "ไม่พบรีวิวนี้"));
        User staff = reviewService.requireStaffOf(review.getShopId(), staffId);
        if (!review.isVisible()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "รีวิวนี้ถูกผู้ดูแลระบบซ่อน/ลบไปแล้ว");
        }
        return save(ReportTarget.REVIEW, reviewId, review.getBookingId(), review.getShopId(), staff.getId(), reason, detail);
    }

    /** เจ้าของสัตว์เลี้ยงรายงานผลประเมินที่ไม่ถูกต้องหรือไม่เหมาะสม */
    public ContentReport reportEvaluation(String evaluationId, String customerId, String reason, String detail) {
        PetEvaluation evaluation = evaluations.findById(evaluationId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "ไม่พบผลประเมินนี้"));
        String owner = bookings.findById(evaluation.getBookingId()).map(Booking::getCustomerId).orElse(null);
        if (customerId == null || !customerId.equals(owner)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "รายงานได้เฉพาะเจ้าของสัตว์เลี้ยงในการจองนี้");
        }
        if (!evaluation.isVisible()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "ผลประเมินนี้ถูกผู้ดูแลระบบซ่อน/ลบไปแล้ว");
        }
        return save(ReportTarget.EVALUATION, evaluationId, evaluation.getBookingId(), evaluation.getShopId(),
                customerId, reason, detail);
    }

    private ContentReport save(ReportTarget type, String targetId, String bookingId, String shopId,
                               String reporterId, String reason, String detail) {
        String why = reason == null ? "" : reason.trim();
        String more = detail == null ? "" : detail.trim();
        if (why.isEmpty() || why.length() > MAX_REASON) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "กรุณาเลือกเหตุผลที่รายงาน");
        }
        if (OTHER_REASON.equals(why) && more.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "กรุณาระบุรายละเอียดเมื่อเลือกเหตุผล \"อื่น ๆ\"");
        }
        if (more.length() > MAX_DETAIL) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "รายละเอียดยาวเกิน " + MAX_DETAIL + " ตัวอักษร");
        }
        // 1 รายการมีรายงานที่รอตรวจได้ทีละ 1 รายงาน
        if (reports.existsByTargetTypeAndTargetIdAndStatus(type, targetId, ReportStatus.PENDING)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, ALREADY_REPORTED_MESSAGE);
        }
        return reports.save(new ContentReport(type, targetId, bookingId, shopId, reporterId, why, more, Instant.now()));
    }

    public List<AdminReportView> list(ReportTarget type) {
        return reports.findByTargetTypeOrderByCreatedAtDesc(type).stream().map(this::toAdminView).toList();
    }

    public ReportCounts counts() {
        return new ReportCounts(reports.countByTargetTypeAndStatus(ReportTarget.REVIEW, ReportStatus.PENDING),
                reports.countByTargetTypeAndStatus(ReportTarget.EVALUATION, ReportStatus.PENDING));
    }

    /** ผู้ดูแลระบบตัดสินรายงาน แล้วแจ้งผลให้ผู้รายงาน (และเจ้าของเนื้อหาเมื่อถูกซ่อน/ลบ) */
    public AdminReportView decide(String reportId, ReportStatus decision, String note, String adminId, String adminName) {
        ContentReport report = reports.findById(reportId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "ไม่พบรายงานนี้"));
        if (decision == null || !DECISIONS.contains(decision)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "ผลการพิจารณาต้องเป็น คงไว้ / ซ่อน / ลบ");
        }
        if (report.getStatus() != ReportStatus.PENDING) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, ALREADY_DECIDED_MESSAGE);
        }
        String text = note == null ? "" : note.trim();
        if (text.length() > MAX_DETAIL) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "หมายเหตุยาวเกิน " + MAX_DETAIL + " ตัวอักษร");
        }
        ContentVisibility visibility = decision == ReportStatus.HIDDEN ? ContentVisibility.HIDDEN
                : decision == ReportStatus.REMOVED ? ContentVisibility.REMOVED : null;
        String authorId = applyToTarget(report, visibility);

        report.decide(decision, text, adminId, adminName, Instant.now());
        ContentReport saved = reports.save(report);

        String what = report.getTargetType() == ReportTarget.REVIEW ? "รีวิว" : "ผลประเมินสัตว์เลี้ยง";
        notifications.save(new Notification(report.getReporterId(), report.getBookingId(),
                "ผู้ดูแลระบบพิจารณารายงาน" + what + "ของคุณแล้ว: " + decision.getLabel()));
        if (visibility != null && authorId != null) {
            notifications.save(new Notification(authorId, report.getBookingId(),
                    what + "ของคุณ" + visibility.getLabel() + (text.isEmpty() ? "" : " (" + text + ")")));
        }
        return toAdminView(saved);
    }

    /** ยกเลิกการซ่อนชั่วคราว: เนื้อหากลับมาแสดงและนับคะแนนเฉลี่ยตามเดิม แล้วแจ้งเจ้าของเนื้อหา */
    public AdminReportView restore(String reportId, String note, String adminId, String adminName) {
        ContentReport report = reports.findById(reportId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "ไม่พบรายงานนี้"));
        if (report.getStatus() != ReportStatus.HIDDEN) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, RESTORE_ONLY_HIDDEN_MESSAGE);
        }
        String text = note == null ? "" : note.trim();
        if (text.length() > MAX_DETAIL) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "หมายเหตุยาวเกิน " + MAX_DETAIL + " ตัวอักษร");
        }
        String authorId = applyToTarget(report, ContentVisibility.VISIBLE);
        report.restore(text, adminId, adminName, Instant.now());
        ContentReport saved = reports.save(report);
        if (authorId != null) {
            String what = report.getTargetType() == ReportTarget.REVIEW ? "รีวิว" : "ผลประเมินสัตว์เลี้ยง";
            notifications.save(new Notification(authorId, report.getBookingId(),
                    what + "ของคุณกลับมาแสดงตามปกติแล้ว (ผู้ดูแลระบบยกเลิกการซ่อน)"));
        }
        return toAdminView(saved);
    }

    /** ซ่อน/ลบ/คืนการแสดงผลเนื้อหาจริง แล้วคืน id ผู้เขียนเนื้อหานั้น (ลูกค้าผู้รีวิว / พนักงานผู้ประเมิน) */
    private String applyToTarget(ContentReport report, ContentVisibility visibility) {
        if (report.getTargetType() == ReportTarget.REVIEW) {
            Review review = reviews.findById(report.getTargetId()).orElse(null);
            if (review == null) return null;
            if (visibility != null) {
                review.setVisibility(visibility);
                reviews.save(review);
                reviewService.recalculateShopRating(review.getShopId()); // คำนวณใหม่: ไม่นับรีวิวที่ถูกซ่อน/ลบ
            }
            return review.getCustomerId();
        }
        PetEvaluation evaluation = evaluations.findById(report.getTargetId()).orElse(null);
        if (evaluation == null) return null;
        if (visibility != null) {
            evaluation.setVisibility(visibility);
            evaluations.save(evaluation);
        }
        return evaluation.getStaffId();
    }

    private AdminReportView toAdminView(ContentReport r) {
        String shopName = r.getShopId() == null ? "-" : shops.findById(r.getShopId()).map(s -> s.getName()).orElse("-");
        String petName = bookings.findById(r.getBookingId()).map(Booking::getPetId)
                .flatMap(pets::findById).map(p -> p.getName()).orElse(null);
        String reporter = nameOf(r.getReporterId());
        if (r.getTargetType() == ReportTarget.REVIEW) {
            Review review = reviews.findById(r.getTargetId()).orElse(null);
            return view(r, shopName, petName, review == null ? "-" : nameOf(review.getCustomerId()), reporter,
                    review == null ? null : review.getRating(), null, null, null,
                    review == null ? null : review.getComment(), review == null ? null : review.getVisibility());
        }
        PetEvaluation e = evaluations.findById(r.getTargetId()).orElse(null);
        return view(r, shopName, petName, e == null ? "-" : nameOf(e.getStaffId()), reporter, null,
                e == null ? null : e.getBehaviorScore(), e == null ? null : e.getFriendlinessScore(),
                e == null ? null : e.getHealthScore(), e == null ? null : e.getNote(), e == null ? null : e.getVisibility());
    }

    private AdminReportView view(ContentReport r, String shopName, String petName, String author, String reporter,
                                 Integer rating, Integer behavior, Integer friendliness, Integer health,
                                 String content, ContentVisibility visibility) {
        return new AdminReportView(r.getId(), r.getTargetType(), r.getTargetId(), r.getBookingId(), r.getShopId(),
                shopName, petName, author, reporter, r.getReason(), r.getDetail(), r.getStatus(), r.getStatus().getLabel(),
                r.getCreatedAt(), r.getDecisionNote(), r.getDecidedByName(), r.getDecidedAt(),
                rating, behavior, friendliness, health, content, visibility);
    }

    private String nameOf(String userId) {
        return userId == null ? "-" : users.findById(userId).map(User::getName).orElse(userId);
    }
}
