package com.must.secondhand.controller;

import com.must.secondhand.common.ApiResponse;
import com.must.secondhand.common.SessionSupport;
import com.must.secondhand.dto.ReportForm;
import com.must.secondhand.service.ReportService;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Any signed-in user can flag a listing; the queue is handled in the admin console. */
@RestController
@RequestMapping("/api/listings")
public class ReportController {

    private final ReportService reportService;

    public ReportController(ReportService reportService) {
        this.reportService = reportService;
    }

    @PostMapping("/{id}/report")
    public ApiResponse<Void> report(@PathVariable Long id, @Valid @RequestBody ReportForm form,
                                    HttpSession session) {
        reportService.report(SessionSupport.requireUserId(session), id, form.reason());
        return ApiResponse.ok("Report submitted, a moderator will review it", null);
    }
}
