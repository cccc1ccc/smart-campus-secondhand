package com.must.secondhand.repository;

import com.must.secondhand.model.entity.ListingReport;
import com.must.secondhand.model.enums.ReportStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ListingReportRepository extends JpaRepository<ListingReport, Long> {

    List<ListingReport> findByStatusOrderByCreatedAtDesc(ReportStatus status);

    List<ListingReport> findAllByOrderByCreatedAtDesc();

    boolean existsByListingIdAndReporterIdAndStatus(Long listingId, Long reporterId, ReportStatus status);

    long countByStatus(ReportStatus status);

    List<ListingReport> findByListingId(Long listingId);
}
