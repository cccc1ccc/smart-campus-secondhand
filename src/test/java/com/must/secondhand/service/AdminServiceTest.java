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
import com.must.secondhand.repository.NotificationRepository;
import com.must.secondhand.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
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

    private AdminService adminService;

    @BeforeEach
    void setUp() {
        // 12400001 is the configured administrator in these tests.
        adminService = new AdminService(userRepository, listingRepository, favoriteRepository,
                matchRecordRepository, statusHistoryRepository, notificationRepository,
                new AdminAccess("12400001,12400005"));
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

        adminService.deleteListing(9L);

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

        assertThatThrownBy(() -> adminService.setBanned(1L, 1L, new BanForm(true, "spam")))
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

        assertThatThrownBy(() -> adminService.setBanned(1L, 5L, new BanForm(true, "spam")))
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

        adminService.setBanned(1L, 2L, new BanForm(true, "  spam listings  "));
        assertThat(target.isBanned()).isTrue();
        assertThat(target.getBannedReason()).isEqualTo("spam listings");
        assertThat(target.getBannedAt()).isNotNull();

        adminService.setBanned(1L, 2L, new BanForm(false, null));
        assertThat(target.isBanned()).isFalse();
        assertThat(target.getBannedReason()).isNull();
        assertThat(target.getBannedAt()).isNull();
    }
}
