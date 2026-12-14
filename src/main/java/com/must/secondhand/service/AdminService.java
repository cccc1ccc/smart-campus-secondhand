package com.must.secondhand.service;

import com.must.secondhand.common.BizException;
import com.must.secondhand.dto.AdminPage;
import com.must.secondhand.dto.AdminReportView;
import com.must.secondhand.dto.AdminUserView;
import com.must.secondhand.dto.BanForm;
import com.must.secondhand.dto.ListingView;
import com.must.secondhand.dto.ModerationActionView;
import com.must.secondhand.model.entity.Listing;
import com.must.secondhand.model.entity.ListingReport;
import com.must.secondhand.model.entity.ModerationAction;
import com.must.secondhand.model.entity.User;
import com.must.secondhand.model.enums.ReportStatus;
import com.must.secondhand.repository.FavoriteRepository;
import com.must.secondhand.repository.ListingReportRepository;
import com.must.secondhand.repository.ListingRepository;
import com.must.secondhand.repository.ListingStatusHistoryRepository;
import com.must.secondhand.repository.MatchRecordRepository;
import com.must.secondhand.repository.ModerationActionRepository;
import com.must.secondhand.repository.NotificationRepository;
import com.must.secondhand.repository.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

/**
 * Moderation actions behind {@code /api/admin}. Two rules shape the design: a moderator can hide a
 * listing before deleting it (so a mistake is recoverable), and every action is written to an
 * append-only audit log. Each method re-checks the caller against the configured admin list, so
 * revoking a number takes effect immediately.
 */
@Service
public class AdminService {

    private final UserRepository userRepository;
    private final ListingRepository listingRepository;
    private final FavoriteRepository favoriteRepository;
    private final MatchRecordRepository matchRecordRepository;
    private final ListingStatusHistoryRepository statusHistoryRepository;
    private final NotificationRepository notificationRepository;
    private final ModerationActionRepository moderationRepository;
    private final ListingReportRepository reportRepository;
    private final ReportService reportService;
    private final AdminAccess adminAccess;

    public AdminService(UserRepository userRepository,
                        ListingRepository listingRepository,
                        FavoriteRepository favoriteRepository,
                        MatchRecordRepository matchRecordRepository,
                        ListingStatusHistoryRepository statusHistoryRepository,
                        NotificationRepository notificationRepository,
                        ModerationActionRepository moderationRepository,
                        ListingReportRepository reportRepository,
                        ReportService reportService,
                        AdminAccess adminAccess) {
        this.userRepository = userRepository;
        this.listingRepository = listingRepository;
        this.favoriteRepository = favoriteRepository;
        this.matchRecordRepository = matchRecordRepository;
        this.statusHistoryRepository = statusHistoryRepository;
        this.notificationRepository = notificationRepository;
        this.moderationRepository = moderationRepository;
        this.reportRepository = reportRepository;
        this.reportService = reportService;
        this.adminAccess = adminAccess;
    }

    /** Loads the caller and refuses anything that is not a currently configured admin. */
    @Transactional(readOnly = true)
    public User requireAdmin(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> BizException.unauthorized("Session expired"));
        adminAccess.requireAdmin(user);
        return user;
    }

    // ------------------------------------------------------------------ listings

    @Transactional(readOnly = true)
    public AdminPage<ListingView> listings(int page, int size, String keyword) {
        int safePage = Math.max(0, page);
        int safeSize = Math.min(100, Math.max(1, size));
        Pageable pageable = PageRequest.of(safePage, safeSize, Sort.by(Sort.Direction.DESC, "createdAt"));
        String query = keyword == null ? "" : keyword.trim();
        Page<Listing> found = query.isEmpty()
                ? listingRepository.findAll(pageable)
                : listingRepository.findByTitleContainingIgnoreCase(query, pageable);
        List<ListingView> items = found.getContent().stream()
                .map(listing -> ListingView.of(listing,
                        favoriteRepository.countByListingId(listing.getId())))
                .toList();
        return new AdminPage<>(items, found.getTotalElements(), found.getNumber(), found.getSize());
    }

    /** Soft moderation: hides the listing from search and the public detail page. */
    @Transactional
    public ListingView hideListing(Long adminId, Long listingId, String reason) {
        User admin = requireAdmin(adminId);
        Listing listing = listingRepository.findById(listingId)
                .orElseThrow(() -> BizException.notFound("Listing not found"));
        if (!listing.isHidden()) {
            listing.setHiddenAt(Instant.now());
            listing.setUpdatedAt(Instant.now());
            listing = listingRepository.save(listing);
            audit(admin, "LISTING_HIDE", "LISTING", listingId, reason, listing.getTitle());
        }
        return ListingView.of(listing, favoriteRepository.countByListingId(listingId));
    }

    @Transactional
    public ListingView restoreListing(Long adminId, Long listingId, String reason) {
        User admin = requireAdmin(adminId);
        Listing listing = listingRepository.findById(listingId)
                .orElseThrow(() -> BizException.notFound("Listing not found"));
        if (listing.isHidden()) {
            listing.setHiddenAt(null);
            listing.setUpdatedAt(Instant.now());
            listing = listingRepository.save(listing);
            audit(admin, "LISTING_RESTORE", "LISTING", listingId, reason, listing.getTitle());
        }
        return ListingView.of(listing, favoriteRepository.countByListingId(listingId));
    }

    /** Hard delete, kept for spam and illegal content; recorded in the audit log first. */
    @Transactional
    public void deleteListing(Long adminId, Long listingId) {
        User admin = requireAdmin(adminId);
        Listing listing = listingRepository.findById(listingId)
                .orElseThrow(() -> BizException.notFound("Listing not found"));
        int reportsOnFile = reportRepository.findByListingId(listingId).size();
        audit(admin, "LISTING_DELETE", "LISTING", listingId, null,
                listing.getTitle() + " (" + reportsOnFile + " report(s) on file)");
        favoriteRepository.deleteByListingId(listingId);
        matchRecordRepository.deleteByListingId(listingId);
        statusHistoryRepository.deleteByListingId(listingId);
        notificationRepository.deleteByListingId(listingId);
        reportService.resolveAllForListing(listingId, adminId, ReportStatus.REMOVED);
        listingRepository.delete(listing);
    }

    // --------------------------------------------------------------------- users

    @Transactional(readOnly = true)
    public List<AdminUserView> users(String keyword) {
        String query = keyword == null ? "" : keyword.trim();
        return userRepository.search(query).stream()
                .map(user -> AdminUserView.of(user, adminAccess.isAdmin(user)))
                .toList();
    }

    @Transactional
    public AdminUserView setBanned(Long adminId, Long userId, BanForm form) {
        User admin = requireAdmin(adminId);
        User target = userRepository.findById(userId)
                .orElseThrow(() -> BizException.notFound("User not found"));
        if (target.getId().equals(admin.getId())) {
            throw new BizException("You cannot ban your own account");
        }
        if (adminAccess.isAdmin(target)) {
            throw BizException.forbidden("Administrator accounts cannot be banned");
        }

        boolean banned = form.bannedValue();
        Instant now = Instant.now();
        target.setBanned(banned);
        if (banned) {
            String reason = form.reason() == null ? null : form.reason().trim();
            target.setBannedReason(reason == null || reason.isEmpty() ? null : reason);
            target.setBannedAt(now);
            Integer hours = form.untilHours();
            target.setBannedUntil(hours == null || hours <= 0 ? null : now.plus(Duration.ofHours(hours)));
            String detail = target.getBannedUntil() == null ? "permanent" : "until " + target.getBannedUntil();
            audit(admin, "USER_BAN", "USER", userId, target.getBannedReason(), detail);
        } else {
            target.setBannedReason(null);
            target.setBannedAt(null);
            target.setBannedUntil(null);
            audit(admin, "USER_UNBAN", "USER", userId, null, null);
        }
        User saved = userRepository.save(target);
        return AdminUserView.of(saved, adminAccess.isAdmin(saved));
    }

    // ------------------------------------------------------------------- reports

    @Transactional(readOnly = true)
    public List<AdminReportView> reports(String status) {
        ReportStatus filter;
        try {
            filter = status == null || status.isBlank() ? ReportStatus.OPEN : ReportStatus.valueOf(status);
        } catch (IllegalArgumentException ex) {
            throw new BizException("Unknown report status");
        }
        return reportRepository.findByStatusOrderByCreatedAtDesc(filter).stream()
                .map(AdminReportView::of)
                .toList();
    }

    @Transactional
    public AdminReportView dismissReport(Long adminId, Long reportId, String reason) {
        User admin = requireAdmin(adminId);
        ListingReport report = reportRepository.findById(reportId)
                .orElseThrow(() -> BizException.notFound("Report not found"));
        if (report.getStatus() == ReportStatus.OPEN) {
            report.setStatus(ReportStatus.DISMISSED);
            report.setHandledAt(Instant.now());
            report.setHandledBy(adminId);
            report = reportRepository.save(report);
            audit(admin, "REPORT_DISMISS", "REPORT", reportId, reason, report.getListingTitle());
        }
        return AdminReportView.of(report);
    }

    // --------------------------------------------------------------------- audit

    @Transactional(readOnly = true)
    public List<ModerationActionView> audit() {
        return moderationRepository.findTop50ByOrderByCreatedAtDesc().stream()
                .map(ModerationActionView::of)
                .toList();
    }

    private void audit(User admin, String action, String targetType, Long targetId,
                       String reason, String detail) {
        moderationRepository.save(new ModerationAction(admin.getId(), admin.getName(), action,
                targetType, targetId, reason, detail));
    }
}
