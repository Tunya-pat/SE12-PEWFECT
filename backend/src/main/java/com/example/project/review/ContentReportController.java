package com.example.project.review;

import java.util.List;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import com.example.project.account.service.AccountAccess;
import com.example.project.review.ReviewViews.AdminReportView;
import com.example.project.review.ReviewViews.ReportCounts;

@RestController
@RequestMapping("/api")
public class ContentReportController {
    private final ContentReportService service;
    private final AccountAccess access;

    public ContentReportController(ContentReportService service, AccountAccess access) {
        this.service = service;
        this.access = access;
    }

    /** พนักงานร้านรายงานรีวิว (PLACEHOLDER: ส่ง staffId จนกว่าจะมีระบบ login) */
    @PostMapping("/reviews/{reviewId}/reports")
    public ContentReport reportReview(@PathVariable String reviewId, @Valid @RequestBody ReportRequest request) {
        return service.reportReview(reviewId, request.reporterId(), request.reason(), request.detail());
    }

    /** เจ้าของสัตว์เลี้ยงรายงานผลประเมิน (PLACEHOLDER: ส่ง customerId จนกว่าจะมีระบบ login) */
    @PostMapping("/evaluations/{evaluationId}/reports")
    public ContentReport reportEvaluation(@PathVariable String evaluationId, @Valid @RequestBody ReportRequest request) {
        return service.reportEvaluation(evaluationId, request.reporterId(), request.reason(), request.detail());
    }

    // ---- หน้าผู้ดูแลระบบ: ใช้บัญชีผู้ดูแลจริง (session ของระบบสมาชิก) เหมือนหน้าแอดมินอื่น ----

    @GetMapping("/admin/content-reports")
    public List<AdminReportView> list(@RequestParam ReportTarget type, HttpServletRequest request) {
        access.requireAdmin(request);
        return service.list(type);
    }

    @GetMapping("/admin/content-reports/counts")
    public ReportCounts counts(HttpServletRequest request) {
        access.requireAdmin(request);
        return service.counts();
    }

    @PostMapping("/admin/content-reports/{reportId}/decision")
    public AdminReportView decide(@PathVariable String reportId, @Valid @RequestBody DecisionRequest body,
                                  HttpServletRequest request) {
        var admin = access.requireAdmin(request);
        return service.decide(reportId, body.decision(), body.note(), admin.id(), admin.fullName());
    }

    /** ยกเลิกการซ่อนชั่วคราว (ใช้ได้เฉพาะรายงานที่ตัดสินว่า "ซ่อนชั่วคราว") */
    @PostMapping("/admin/content-reports/{reportId}/restore")
    public AdminReportView restore(@PathVariable String reportId, @RequestBody(required = false) RestoreRequest body,
                                   HttpServletRequest request) {
        var admin = access.requireAdmin(request);
        return service.restore(reportId, body == null ? null : body.note(), admin.id(), admin.fullName());
    }

    public record RestoreRequest(String note) {}

    public record ReportRequest(@NotBlank String reporterId, String reason, String detail) {}

    public record DecisionRequest(@NotNull ReportStatus decision, String note) {}
}
