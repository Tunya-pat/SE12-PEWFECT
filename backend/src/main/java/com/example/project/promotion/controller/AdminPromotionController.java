package com.example.project.promotion.controller;

import java.util.List;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import com.example.project.external.auth.CurrentUserProvider;
import com.example.project.promotion.dto.PromotionDtos.PromotionReviewResponse;
import com.example.project.promotion.dto.PromotionDtos.ReviewDecisionRequest;
import com.example.project.promotion.dto.ReviewVerdict;
import com.example.project.promotion.model.ApprovalStatus;
import com.example.project.promotion.service.PromotionReviewService;

/** แอดมิน: ตรวจสอบและอนุมัติโปรโมชั่นของทุกร้าน */
@RestController
@RequestMapping("/api/admin/promotions")
public class AdminPromotionController {
    private final PromotionReviewService service;
    private final CurrentUserProvider currentUser;

    public AdminPromotionController(PromotionReviewService service, CurrentUserProvider currentUser) {
        this.service = service;
        this.currentUser = currentUser;
    }

    /** ?q=&verdict=SUITABLE|REVIEW|NOT_SUITABLE&approval=PENDING|APPROVED|REJECTED — รอตรวจขึ้นก่อน */
    @GetMapping
    public List<PromotionReviewResponse> list(@RequestParam(required = false) String q,
                                              @RequestParam(required = false) ReviewVerdict verdict,
                                              @RequestParam(required = false) ApprovalStatus approval) {
        return service.list(currentUser.get(), q, verdict, approval);
    }

    @GetMapping("/{promotionId}")
    public PromotionReviewResponse get(@PathVariable String promotionId) {
        return service.get(currentUser.get(), promotionId);
    }

    @PostMapping("/{promotionId}/decision")
    public PromotionReviewResponse decide(@PathVariable String promotionId, @Valid @RequestBody ReviewDecisionRequest req) {
        return service.decide(currentUser.get(), promotionId, req.decision(), req.note());
    }
}
