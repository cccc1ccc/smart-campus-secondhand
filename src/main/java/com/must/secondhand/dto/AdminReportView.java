package com.must.secondhand.dto;

import com.must.secondhand.model.entity.ListingReport;
import com.must.secondhand.model.enums.ReportStatus;

import java.time.Instant;

/** A listing report as shown in the admin console. */
public record AdminReportView(
        Long id,
        Long listingId,
        String listingTitle,
        Long reporterId,
        String reporterName,
        String reason,
        ReportStatus status,
        Instant createdAt,
        Instant handledAt,
        Long handledBy
) {

    public static AdminReportView of(ListingReport report) {
        return new AdminReportView(report.getId(), report.getListingId(), report.getListingTitle(),
                report.getReporterId(), report.getReporterName(), report.getReason(), report.getStatus(),
                report.getCreatedAt(), report.getHandledAt(), report.getHandledBy());
    }
}
