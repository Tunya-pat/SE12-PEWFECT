package com.example.project.review;

import java.time.Instant;
import java.util.List;
import java.util.function.ToIntFunction;
import org.springframework.beans.factory.annotation.Autowired;
import com.example.project.chat.ChatLiveEvents;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import com.example.project.booking.Booking;
import com.example.project.booking.BookingStatus;
import com.example.project.servicestatus.ServiceStatus;
import com.example.project.review.ReviewViews.BookingEvaluationState;
import com.example.project.review.ReviewViews.EvaluationView;
import com.example.project.review.ReviewViews.PetProfileView;
import com.example.project.review.ReviewViews.PetSummary;
import com.example.project.servicestatus.ServiceStatusService;
// PLACEHOLDER: เปลี่ยนเป็นคลาสจริงของทีม user / pet / shop เมื่อรวมโค้ด
import com.example.project.placeholder.DemoShopRepository;
import com.example.project.placeholder.DemoUserRepository;
import com.example.project.placeholder.PetProfile;
import com.example.project.placeholder.PetProfileRepository;
import com.example.project.placeholder.User;
import com.example.project.placeholder.UserRole;

/** ระบบประเมินสัตว์เลี้ยง (Pet_Evaluation) โดยพนักงานร้าน และหน้าโปรไฟล์สัตว์เลี้ยงที่แสดงผลประเมิน */
@Service
public class PetEvaluationService {
    static final String INVALID_SCORE_MESSAGE = "คะแนนประเมินแต่ละด้านต้องอยู่ระหว่าง 1–5";
    static final String ALREADY_EVALUATED_MESSAGE = "การจองนี้ประเมินสัตว์เลี้ยงไปแล้ว";
    static final String NOT_COMPLETED_MESSAGE = "ประเมินสัตว์เลี้ยงได้หลังการให้บริการเสร็จสิ้น";
    static final int MAX_NOTE = 1000;

    private final PetEvaluationRepository evaluations;
    private final ContentReportRepository reports;
    private final ServiceStatusService status;
    private final PetProfileRepository pets;
    private ChatLiveEvents live; // ไม่มีในเทส

    @Autowired(required = false)
    void setLive(ChatLiveEvents live) { this.live = live; }
    private final DemoUserRepository users;
    private final DemoShopRepository shops;

    public PetEvaluationService(PetEvaluationRepository evaluations, ContentReportRepository reports, ServiceStatusService status,
                                PetProfileRepository pets, DemoUserRepository users, DemoShopRepository shops) {
        this.evaluations = evaluations;
        this.reports = reports;
        this.status = status;
        this.pets = pets;
        this.users = users;
        this.shops = shops;
    }

    static boolean validScore(Integer score) {
        return score != null && score >= PetEvaluation.MIN_SCORE && score <= PetEvaluation.MAX_SCORE;
    }

    public BookingEvaluationState stateFor(String bookingId) {
        Booking booking = status.requireBooking(bookingId);
        EvaluationView view = evaluations.findByBookingId(bookingId).map(this::toView).orElse(null);
        return new BookingEvaluationState(bookingId, booking.getPetId(), isCompleted(booking), view);
    }

    /** ประเมินได้หลังบริการเสร็จสิ้น (เงื่อนไขเดียวกับการรีวิวร้าน) */
    private boolean isCompleted(Booking booking) {
        return booking.status == BookingStatus.COMPLETED
                || status.currentStatus(booking.getId()).orElse(null) == ServiceStatus.COMPLETED;
    }

    /** ขั้น 1–1.3: พนักงานเขียนผลประเมินสัตว์เลี้ยง → ตรวจคะแนน → บันทึก */
    public EvaluationView evaluate(String bookingId, String staffId, Integer behavior, Integer friendliness,
                                   Integer health, String note) {
        Booking booking = status.requireBooking(bookingId);
        User staff = staffId == null ? null : users.findById(staffId).orElse(null);
        if (staff == null || staff.getRole() != UserRole.STAFF || !booking.getShopId().equals(staff.getShopId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "ประเมินได้เฉพาะพนักงานของร้านที่ให้บริการ");
        }
        // 1.1 ตรวจคะแนน
        if (!validScore(behavior) || !validScore(friendliness) || !validScore(health)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, INVALID_SCORE_MESSAGE);
        }
        String text = note == null ? "" : note.trim();
        if (text.length() > MAX_NOTE) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "บันทึกเพิ่มเติมยาวเกิน " + MAX_NOTE + " ตัวอักษร");
        }
        if (!isCompleted(booking)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, NOT_COMPLETED_MESSAGE);
        }
        if (booking.getPetId() == null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "การจองนี้ไม่มีข้อมูลสัตว์เลี้ยง");
        }
        if (evaluations.existsByBookingId(bookingId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, ALREADY_EVALUATED_MESSAGE);
        }
        // 1.2 บันทึกผลประเมิน (unique index กันการกดส่งซ้ำพร้อมกัน)
        try {
            PetEvaluation saved = evaluations.save(new PetEvaluation(bookingId, booking.getPetId(), booking.getShopId(),
                    staff.getId(), behavior, friendliness, health, text, Instant.now()));
            if (live != null) live.bookingChanged(bookingId); // ลูกค้าเห็นผลประเมินทันที
            return toView(saved);
        } catch (DuplicateKeyException e) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, ALREADY_EVALUATED_MESSAGE);
        }
    }

    /** หน้าโปรไฟล์สัตว์เลี้ยง: ข้อมูลน้อง + ผลประเมินทุกครั้ง */
    public PetProfileView profile(String petId) {
        PetProfile pet = pets.findById(petId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "ไม่พบสัตว์เลี้ยงนี้"));
        List<PetEvaluation> list = visibleOf(petId);
        return new PetProfileView(pet.getId(), pet.getName(), pet.getSpecies(), pet.getOwnerId(),
                pet.getOwnerId() == null ? "-" : users.findById(pet.getOwnerId()).map(User::getName).orElse("-"),
                list.size(),
                average(list, PetEvaluation::getBehaviorScore),
                average(list, PetEvaluation::getFriendlinessScore),
                average(list, PetEvaluation::getHealthScore),
                average(list, e -> e.getBehaviorScore() + e.getFriendlinessScore() + e.getHealthScore(), 3),
                list.stream().map(this::toView).toList());
    }

    /** สัตว์เลี้ยงทั้งหมดของเจ้าของ (ใช้ในหน้ารายการ "สัตว์เลี้ยงของฉัน") */
    public List<PetSummary> petsOf(String ownerId) {
        return pets.findByOwnerId(ownerId).stream().map(p -> {
            List<PetEvaluation> list = visibleOf(p.getId());
            return new PetSummary(p.getId(), p.getName(), p.getSpecies(), list.size(),
                    average(list, e -> e.getBehaviorScore() + e.getFriendlinessScore() + e.getHealthScore(), 3));
        }).toList();
    }

    /** ผลประเมินที่แสดงในโปรไฟล์ (ไม่รวมที่ผู้ดูแลระบบซ่อน/ลบ) */
    private List<PetEvaluation> visibleOf(String petId) {
        return evaluations.findByPetIdOrderByCreatedAtDesc(petId).stream().filter(PetEvaluation::isVisible).toList();
    }

    static Double average(List<PetEvaluation> list, ToIntFunction<PetEvaluation> score) {
        return average(list, score, 1);
    }

    /** ค่าเฉลี่ย (ทศนิยม 1 ตำแหน่ง) หรือ null ถ้ายังไม่มีผลประเมิน; divisor ใช้เฉลี่ยผลรวมหลายด้าน */
    static Double average(List<PetEvaluation> list, ToIntFunction<PetEvaluation> score, int divisor) {
        if (list.isEmpty()) return null;
        double avg = list.stream().mapToInt(score).average().orElse(0) / divisor;
        return Math.round(avg * 10) / 10.0;
    }

    EvaluationView toView(PetEvaluation e) {
        return new EvaluationView(e.getId(), e.getBookingId(), e.getPetId(), e.getShopId(),
                shops.findById(e.getShopId()).map(s -> s.getName()).orElse("-"),
                e.getStaffId(), users.findById(e.getStaffId()).map(User::getName).orElse("พนักงานร้าน"),
                e.getBehaviorScore(), e.getFriendlinessScore(), e.getHealthScore(), e.getAverageScore(),
                e.getNote(), e.getCreatedAt(), e.getVisibility(), e.getVisibility().getLabel(),
                reports.existsByTargetTypeAndTargetIdAndStatus(ReportTarget.EVALUATION, e.getId(), ReportStatus.PENDING));
    }
}
