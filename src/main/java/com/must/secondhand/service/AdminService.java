package com.must.secondhand.service;

import com.must.secondhand.common.BizException;
import com.must.secondhand.dto.AdminPage;
import com.must.secondhand.dto.AdminUserView;
import com.must.secondhand.dto.BanForm;
import com.must.secondhand.dto.ListingView;
import com.must.secondhand.model.entity.Listing;
import com.must.secondhand.model.entity.User;
import com.must.secondhand.repository.FavoriteRepository;
import com.must.secondhand.repository.ListingRepository;
import com.must.secondhand.repository.ListingStatusHistoryRepository;
import com.must.secondhand.repository.MatchRecordRepository;
import com.must.secondhand.repository.NotificationRepository;
import com.must.secondhand.repository.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

/**
 * Moderation actions behind {@code /api/admin}: delete any listing and ban or unban users.
 * Every method re-checks the caller against the configured admin list, so revoking a
 * number takes effect immediately.
 */
@Service
public class AdminService {

    private final UserRepository userRepository;
    private final ListingRepository listingRepository;
    private final FavoriteRepository favoriteRepository;
    private final MatchRecordRepository matchRecordRepository;
    private final ListingStatusHistoryRepository statusHistoryRepository;
    private final NotificationRepository notificationRepository;
    private final AdminAccess adminAccess;

    public AdminService(UserRepository userRepository,
                        ListingRepository listingRepository,
                        FavoriteRepository favoriteRepository,
                        MatchRecordRepository matchRecordRepository,
                        ListingStatusHistoryRepository statusHistoryRepository,
                        NotificationRepository notificationRepository,
                        AdminAccess adminAccess) {
        this.userRepository = userRepository;
        this.listingRepository = listingRepository;
        this.favoriteRepository = favoriteRepository;
        this.matchRecordRepository = matchRecordRepository;
        this.statusHistoryRepository = statusHistoryRepository;
        this.notificationRepository = notificationRepository;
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

    /** Removes a listing and everything that points at it, regardless of who owns it. */
    @Transactional
    public void deleteListing(Long listingId) {
        Listing listing = listingRepository.findById(listingId)
                .orElseThrow(() -> BizException.notFound("Listing not found"));
        favoriteRepository.deleteByListingId(listingId);
        matchRecordRepository.deleteByListingId(listingId);
        statusHistoryRepository.deleteByListingId(listingId);
        notificationRepository.deleteByListingId(listingId);
        listingRepository.delete(listing);
    }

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
        target.setBanned(banned);
        if (banned) {
            String reason = form.reason() == null ? null : form.reason().trim();
            target.setBannedReason(reason == null || reason.isEmpty() ? null : reason);
            target.setBannedAt(Instant.now());
        } else {
            target.setBannedReason(null);
            target.setBannedAt(null);
        }
        User saved = userRepository.save(target);
        return AdminUserView.of(saved, adminAccess.isAdmin(saved));
    }
}
