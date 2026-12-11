package com.example.project.review;

import java.util.List;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import com.example.project.review.ReviewViews.BookingEvaluationState;
import com.example.project.review.ReviewViews.EvaluationView;
import com.example.project.review.ReviewViews.PetProfileView;
import com.example.project.review.ReviewViews.PetSummary;

@RestController
@RequestMapping("/api")
public class PetEvaluationController {
    private final PetEvaluationService service;

    public PetEvaluationController(PetEvaluationService service) { this.service = service; }

    @GetMapping("/bookings/{bookingId}/evaluation")
    public BookingEvaluationState state(@PathVariable String bookingId) {
        return service.stateFor(bookingId);
    }

    /** พนักงานร้านประเมินสัตว์เลี้ยงของการจองนี้ */
    @PostMapping("/bookings/{bookingId}/evaluation")
    public EvaluationView evaluate(@PathVariable String bookingId, @Valid @RequestBody WriteEvaluation request) {
        return service.evaluate(bookingId, request.staffId(), request.behaviorScore(), request.friendlinessScore(),
                request.healthScore(), request.note());
    }

    /** โปรไฟล์สัตว์เลี้ยงพร้อมผลประเมินทั้งหมด */
    @GetMapping("/pets/{petId}/profile")
    public PetProfileView profile(@PathVariable String petId) {
        return service.profile(petId);
    }

    /** สัตว์เลี้ยงของเจ้าของ (PLACEHOLDER: เมื่อมี login ให้ใช้ผู้ใช้ที่เข้าสู่ระบบแทน ownerId) */
    @GetMapping("/pets")
    public List<PetSummary> pets(@RequestParam String ownerId) {
        return service.petsOf(ownerId);
    }

    // PLACEHOLDER: รับ staffId จาก body จนกว่าจะมีระบบ login (คะแนนตรวจใน service เพื่อส่งข้อความภาษาไทยกลับ)
    public record WriteEvaluation(@NotBlank String staffId, Integer behaviorScore, Integer friendlinessScore,
                                  Integer healthScore, String note) {}
}
