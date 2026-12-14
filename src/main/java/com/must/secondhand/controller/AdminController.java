package com.must.secondhand.controller;

import com.must.secondhand.common.ApiResponse;
import com.must.secondhand.common.SessionSupport;
import com.must.secondhand.dto.AdminPage;
import com.must.secondhand.dto.AdminReportView;
import com.must.secondhand.dto.AdminUserView;
import com.must.secondhand.dto.BanForm;
import com.must.secondhand.dto.HideForm;
import com.must.secondhand.dto.ListingView;
import com.must.secondhand.dto.ModerationActionView;
import com.must.secondhand.service.AdminService;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Moderation endpoints. Every call resolves the caller through {@link AdminService#requireAdmin}
 * so a non-admin sees 403 and a revoked admin loses access on the next request.
 */
@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private final AdminService adminService;

    public AdminController(AdminService adminService) {
        this.adminService = adminService;
    }

    @GetMapping("/listings")
    public ApiResponse<AdminPage<ListingView>> listings(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String keyword,
            HttpSession session) {
        adminService.requireAdmin(SessionSupport.requireUserId(session));
        return ApiResponse.ok(adminService.listings(page, size, keyword));
    }

    /** Preferred moderation step: reversible, and cheaper to defend than a hard delete. */
    @PostMapping("/listings/{id}/hide")
    public ApiResponse<ListingView> hideListing(@PathVariable Long id,
                                                @Valid @RequestBody(required = false) HideForm form,
                                                HttpSession session) {
        Long adminId = SessionSupport.requireUserId(session);
        adminService.requireAdmin(adminId);
        return ApiResponse.ok("Listing hidden",
                adminService.hideListing(adminId, id, form == null ? null : form.reasonOrNull()));
    }

    @PostMapping("/listings/{id}/restore")
    public ApiResponse<ListingView> restoreListing(@PathVariable Long id,
                                                   @Valid @RequestBody(required = false) HideForm form,
                                                   HttpSession session) {
        Long adminId = SessionSupport.requireUserId(session);
        adminService.requireAdmin(adminId);
        return ApiResponse.ok("Listing restored",
                adminService.restoreListing(adminId, id, form == null ? null : form.reasonOrNull()));
    }

    @DeleteMapping("/listings/{id}")
    public ApiResponse<Void> deleteListing(@PathVariable Long id, HttpSession session) {
        Long adminId = SessionSupport.requireUserId(session);
        adminService.requireAdmin(adminId);
        adminService.deleteListing(adminId, id);
        return ApiResponse.ok("Listing deleted", null);
    }

    @GetMapping("/users")
    public ApiResponse<List<AdminUserView>> users(@RequestParam(required = false) String keyword,
                                                  HttpSession session) {
        adminService.requireAdmin(SessionSupport.requireUserId(session));
        return ApiResponse.ok(adminService.users(keyword));
    }

    @PostMapping("/users/{id}/ban")
    public ApiResponse<AdminUserView> ban(@PathVariable Long id, @Valid @RequestBody BanForm form,
                                          HttpSession session) {
        Long adminId = SessionSupport.requireUserId(session);
        adminService.requireAdmin(adminId);
        return ApiResponse.ok(form.bannedValue() ? "User banned" : "User unbanned",
                adminService.setBanned(adminId, id, form));
    }

    @GetMapping("/reports")
    public ApiResponse<List<AdminReportView>> reports(@RequestParam(required = false) String status,
                                                      HttpSession session) {
        adminService.requireAdmin(SessionSupport.requireUserId(session));
        return ApiResponse.ok(adminService.reports(status));
    }

    @PostMapping("/reports/{id}/dismiss")
    public ApiResponse<AdminReportView> dismissReport(@PathVariable Long id,
                                                      @Valid @RequestBody(required = false) HideForm form,
                                                      HttpSession session) {
        Long adminId = SessionSupport.requireUserId(session);
        adminService.requireAdmin(adminId);
        return ApiResponse.ok("Report dismissed",
                adminService.dismissReport(adminId, id, form == null ? null : form.reasonOrNull()));
    }

    /** Newest 50 moderation actions, so every decision has a named author and a timestamp. */
    @GetMapping("/audit")
    public ApiResponse<List<ModerationActionView>> audit(HttpSession session) {
        adminService.requireAdmin(SessionSupport.requireUserId(session));
        return ApiResponse.ok(adminService.audit());
    }
}
