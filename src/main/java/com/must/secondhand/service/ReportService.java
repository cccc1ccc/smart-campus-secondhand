package com.must.secondhand.service;

import com.must.secondhand.common.BizException;
import com.must.secondhand.model.entity.Listing;
import com.must.secondhand.model.entity.ListingReport;
import com.must.secondhand.model.entity.User;
import com.must.secondhand.model.enums.ReportStatus;
import com.must.secondhand.repository.ListingReportRepository;
import com.must.secondhand.repository.ListingRepository;
import com.must.secondhand.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

/**
 * User-facing reporting of a listing. One open report per user and listing keeps the queue usable;
 * moderators handle the queue from the admin console, where every decision is audited.
 */
@Service
public class ReportService {

    private final ListingRepository listingRepository;
    private final ListingReportRepository reportRepository;
    private final UserRepository userRepository;

    public ReportService(ListingRepository listingRepository,
                         ListingReportRepository reportRepository,
                         UserRepository userRepository) {
        this.listingRepository = listingRepository;
        this.reportRepository = reportRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public void report(Long userId, Long listingId, String reason) {
        Listing listing = listingRepository.findWithSellerById(listingId)
                .orElseThrow(() -> BizException.notFound("Listing not found"));
        if (listing.isHidden()) {
            throw BizException.notFound("Listing not found");
        }
        if (listing.getSeller().getId().equals(userId)) {
            throw new BizException("You cannot report your own listing");
        }
        if (reportRepository.existsByListingIdAndReporterIdAndStatus(listingId, userId, ReportStatus.OPEN)) {
            throw new BizException("You have already reported this listing; a moderator will review it");
        }
        User reporter = userRepository.findById(userId)
                .orElseThrow(() -> BizException.unauthorized("Session expired"));

        ListingReport report = new ListingReport();
        report.setListingId(listingId);
        report.setListingTitle(listing.getTitle());
        report.setReporterId(userId);
        report.setReporterName(reporter.getName());
        report.setReason(reason == null ? "" : reason.trim());
        report.setStatus(ReportStatus.OPEN);
        reportRepository.save(report);
    }

    @Transactional(readOnly = true)
    public long openCount() {
        return reportRepository.countByStatus(ReportStatus.OPEN);
    }

    /** Called when a reported listing is removed, so the queue does not keep stale open items. */
    @Transactional
    public void resolveAllForListing(Long listingId, Long adminId, ReportStatus status) {
        for (ListingReport report : reportRepository.findByListingId(listingId)) {
            if (report.getStatus() == ReportStatus.OPEN) {
                report.setStatus(status);
                report.setHandledAt(Instant.now());
                report.setHandledBy(adminId);
                reportRepository.save(report);
            }
        }
    }
}
