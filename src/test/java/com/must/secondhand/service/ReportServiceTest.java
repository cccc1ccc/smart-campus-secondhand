package com.must.secondhand.service;

import com.must.secondhand.common.BizException;
import com.must.secondhand.model.entity.Listing;
import com.must.secondhand.model.entity.ListingReport;
import com.must.secondhand.model.entity.User;
import com.must.secondhand.model.enums.ReportStatus;
import com.must.secondhand.repository.ListingReportRepository;
import com.must.secondhand.repository.ListingRepository;
import com.must.secondhand.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ReportServiceTest {

    @Mock
    private ListingRepository listingRepository;
    @Mock
    private ListingReportRepository reportRepository;
    @Mock
    private UserRepository userRepository;

    private ReportService reportService;

    @BeforeEach
    void setUp() {
        reportService = new ReportService(listingRepository, reportRepository, userRepository);
    }

    private Listing listingOwnedBy(long sellerId) {
        User seller = new User("Seller", "1240000" + sellerId,
                "1240000" + sellerId + "@student.must.edu.mo", "hash");
        seller.setId(sellerId);
        Listing listing = new Listing();
        listing.setId(50L);
        listing.setTitle("Desk lamp");
        listing.setSeller(seller);
        return listing;
    }

    @Test
    @DisplayName("A seller cannot report their own listing")
    void cannotReportOwnListing() {
        when(listingRepository.findWithSellerById(50L)).thenReturn(Optional.of(listingOwnedBy(3L)));

        assertThatThrownBy(() -> reportService.report(3L, 50L, "spam"))
                .isInstanceOfSatisfying(BizException.class,
                        ex -> assertThat(ex.getMessage()).contains("own listing"));
        verify(reportRepository, never()).save(any());
    }

    @Test
    @DisplayName("The same user cannot open two reports on one listing")
    void duplicateReportIsRejected() {
        when(listingRepository.findWithSellerById(50L)).thenReturn(Optional.of(listingOwnedBy(3L)));
        when(reportRepository.existsByListingIdAndReporterIdAndStatus(50L, 4L, ReportStatus.OPEN))
                .thenReturn(true);

        assertThatThrownBy(() -> reportService.report(4L, 50L, "duplicate"))
                .isInstanceOfSatisfying(BizException.class,
                        ex -> assertThat(ex.getMessage()).contains("already reported"));
        verify(reportRepository, never()).save(any());
    }

    @Test
    @DisplayName("A report snapshots the listing title and opens with the reporter")
    void reportIsStoredOpen() {
        when(listingRepository.findWithSellerById(50L)).thenReturn(Optional.of(listingOwnedBy(3L)));
        User reporter = new User("Buyer", "12400004", "12400004@student.must.edu.mo", "hash");
        reporter.setId(4L);
        when(userRepository.findById(4L)).thenReturn(Optional.of(reporter));
        when(reportRepository.save(any(ListingReport.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        reportService.report(4L, 50L, "  misleading photo  ");

        ArgumentCaptor<ListingReport> captor = ArgumentCaptor.forClass(ListingReport.class);
        verify(reportRepository).save(captor.capture());
        ListingReport saved = captor.getValue();
        assertThat(saved.getListingId()).isEqualTo(50L);
        assertThat(saved.getListingTitle()).isEqualTo("Desk lamp");
        assertThat(saved.getReporterId()).isEqualTo(4L);
        assertThat(saved.getReporterName()).isEqualTo("Buyer");
        assertThat(saved.getReason()).isEqualTo("misleading photo");
        assertThat(saved.getStatus()).isEqualTo(ReportStatus.OPEN);
    }
}
