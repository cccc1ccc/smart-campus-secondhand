package com.must.secondhand.service;

import com.must.secondhand.common.BizException;
import com.must.secondhand.dto.BanForm;
import com.must.secondhand.model.entity.Listing;
import com.must.secondhand.model.entity.User;
import com.must.secondhand.model.enums.UserRole;
import com.must.secondhand.repository.FavoriteRepository;
import com.must.secondhand.repository.ListingRepository;
import com.must.secondhand.repository.ListingStatusHistoryRepository;
import com.must.secondhand.repository.MatchRecordRepository;
import com.must.secondhand.repository.ListingReportRepository;
import com.must.secondhand.repository.ModerationActionRepository;
import com.must.secondhand.repository.NotificationRepository;
import com.must.secondhand.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminServiceTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private ListingRepository listingRepository;
    @Mock
    private FavoriteRepository favoriteRepository;
    @Mock
    private MatchRecordRepository matchRecordRepository;
    @Mock
    private ListingStatusHistoryRepository statusHistoryRepository;
    @Mock
    private NotificationRepository notificationRepository;
    @Mock
    private ModerationActionRepository moderationRepository;
    @Mock
    private ListingReportRepository reportRepository;
    @Mock
    private ReportService reportService;

    private AdminService adminService;

    @BeforeEach
    void setUp() {
        // 12400001 is the configured administrator in these tests.
        adminService = new AdminService(userRepository, listingRepository, favoriteRepository,
                matchRecordRepository, statusHistoryRepository, notificationRepository,
                moderationRepository, reportRepository, reportService,
                new AdminAccess("12400001,12400005"));
        lenient().when(moderationRepository.save(any(com.must.secondhand.model.entity.ModerationAction.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
    }

    private User admin() {
        User admin = new User("Admin", "12400001", "12400001@teacher.must.edu.mo", "hash");
        admin.setId(1L);
        admin.setRole(UserRole.TEACHER);
        return admin;
    }

    private User student(long id) {
        User student = new User("Student", "124000" + id, "124000" + id + "@student.must.edu.mo", "hash");
        student.setId(id);
        student.setRole(UserRole.STUDENT);
        return student;
    }

    @Test
    @DisplayName("A student is refused admin access with 403")
    void studentIsForbidden() {
        User student = student(2L);
        when(userRepository.findById(2L)).thenReturn(Optional.of(student));

        assertThatThrownBy(() -> adminService.requireAdmin(2L))
                .isInstanceOfSatisfying(BizException.class,
                        ex -> assertThat(ex.getStatus()).isEqualTo(HttpStatus.FORBIDDEN));
    }

    @Test
    @DisplayName("A number removed from the list loses admin access immediately")
    void revokedAdminIsForbidden() {
        User stale = student(3L);
        when(userRepository.findById(3L)).thenReturn(Optional.of(stale));

        assertThatThrownBy(() -> adminService.requireAdmin(3L))
                .isInstanceOfSatisfying(BizException.class,
                        ex -> assertThat(ex.getStatus()).isEqualTo(HttpStatus.FORBIDDEN));
    }

    @Test
    @DisplayName("Deleting a listing clears favorites, matches, history and notifications")
    void deleteListingRemovesDependents() {
        Listing listing = new Listing();
        listing.setId(9L);
        when(listingRepository.findById(9L)).thenReturn(Optional.of(listing));
        when(userRepository.findById(1L)).thenReturn(Optional.of(admin()));

        adminService.deleteListing(1L, 9L);

        verify(favoriteRepository).deleteByListingId(9L);
        verify(matchRecordRepository).deleteByListingId(9L);
        verify(statusHistoryRepository).deleteByListingId(9L);
        verify(notificationRepository).deleteByListingId(9L);
        verify(listingRepository).delete(listing);
    }

    @Test
    @DisplayName("An admin cannot ban their own account")
    void cannotBanSelf() {
        User admin = admin();
        when(userRepository.findById(1L)).thenReturn(Optional.of(admin));

        assertThatThrownBy(() -> adminService.setBanned(1L, 1L, new BanForm(true, "spam", null)))
                .isInstanceOfSatisfying(BizException.class,
                        ex -> assertThat(ex.getMessage()).contains("cannot ban your own"));
        verify(userRepository, never()).save(any());
    }

    @Test
    @DisplayName("Administrator accounts cannot be banned")
    void cannotBanAnotherAdmin() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(admin()));
        User otherAdmin = new User("Admin2", "12400005", "12400005@teacher.must.edu.mo", "hash");
        otherAdmin.setId(5L);
        otherAdmin.setRole(UserRole.TEACHER);
        when(userRepository.findById(5L)).thenReturn(Optional.of(otherAdmin));

        assertThatThrownBy(() -> adminService.setBanned(1L, 5L, new BanForm(true, "spam", null)))
                .isInstanceOfSatisfying(BizException.class,
                        ex -> assertThat(ex.getStatus()).isEqualTo(HttpStatus.FORBIDDEN));
    }

    @Test
    @DisplayName("Banning stores a reason and timestamp; unbanning clears them")
    void banAndUnban() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(admin()));
        User target = student(2L);
        when(userRepository.findById(2L)).thenReturn(Optional.of(target));
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        adminService.setBanned(1L, 2L, new BanForm(true, "  spam listings  ", null));
        assertThat(target.isBanned()).isTrue();
        assertThat(target.getBannedReason()).isEqualTo("spam listings");
        assertThat(target.getBannedAt()).isNotNull();

        adminService.setBanned(1L, 2L, new BanForm(false, null, null));
        assertThat(target.isBanned()).isFalse();
        assertThat(target.getBannedReason()).isNull();
        assertThat(target.getBannedAt()).isNull();
    }

    @Test
    @DisplayName("Hiding sets the timestamp, keeps the row and writes an audit entry")
    void hideIsReversibleAndAudited() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(admin()));
        User seller = student(2L);
        Listing listing = new Listing();
        listing.setId(9L);
        listing.setTitle("Desk lamp");
        listing.setSeller(seller);
        listing.setCategory(com.must.secondhand.model.enums.Category.OTHER);
        listing.setCondition(com.must.secondhand.model.enums.ItemCondition.GOOD);
        listing.setPrice(new java.math.BigDecimal("12.00"));
        when(listingRepository.findById(9L)).thenReturn(Optional.of(listing));
        when(listingRepository.save(any(Listing.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(favoriteRepository.countByListingId(9L)).thenReturn(0L);

        adminService.hideListing(1L, 9L, "wrong category");

        assertThat(listing.isHidden()).isTrue();
        assertThat(listing.getHiddenAt()).isNotNull();
        verify(listingRepository, never()).delete(any(Listing.class));
        ArgumentCaptor<com.must.secondhand.model.entity.ModerationAction> captor =
                ArgumentCaptor.forClass(com.must.secondhand.model.entity.ModerationAction.class);
        verify(moderationRepository).save(captor.capture());
        assertThat(captor.getValue().getAction()).isEqualTo("LISTING_HIDE");
        assertThat(captor.getValue().getReason()).isEqualTo("wrong category");
    }

    @Test
    @DisplayName("A timed ban stores an expiry that a later login can honour")
    void timedBanStoresExpiry() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(admin()));
        User target = student(2L);
        when(userRepository.findById(2L)).thenReturn(Optional.of(target));
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        adminService.setBanned(1L, 2L, new BanForm(true, "spam", 24));

        assertThat(target.isBanned()).isTrue();
        assertThat(target.getBannedUntil()).isNotNull();
        assertThat(target.getBannedUntil()).isAfter(java.time.Instant.now().plusSeconds(23 * 3600));
    }
}
