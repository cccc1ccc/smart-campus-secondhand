package com.must.secondhand.service;

import com.must.secondhand.common.PageResult;
import com.must.secondhand.dto.NotificationView;
import com.must.secondhand.model.entity.Notification;
import com.must.secondhand.model.entity.User;
import com.must.secondhand.model.enums.ListingStatus;
import com.must.secondhand.model.enums.NotificationType;
import com.must.secondhand.model.enums.RequestStatus;
import com.must.secondhand.repository.BuyRequestRepository;
import com.must.secondhand.repository.NotificationRepository;
import com.must.secondhand.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Creates and reads in-system notifications (REQ-8.1).
 * A failing notification never rolls back the business operation, it is logged and retried once.
 */
@Service
public class NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);
    private static final Duration RETENTION = Duration.ofDays(90);
    private static final Pattern LEGACY_SCORE = Pattern.compile("score\\s+(\\d+(?:\\.\\d+)?)", Pattern.CASE_INSENSITIVE);

    private final NotificationRepository notificationRepository;
    private final UserRepository userRepository;
    private final BuyRequestRepository buyRequestRepository;

    public NotificationService(NotificationRepository notificationRepository, UserRepository userRepository,
                               BuyRequestRepository buyRequestRepository) {
        this.notificationRepository = notificationRepository;
        this.userRepository = userRepository;
        this.buyRequestRepository = buyRequestRepository;
    }

    /** Runs in its own transaction so a notification failure cannot break the caller. */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void notifyUser(Long userId, NotificationType type, String title, String body,
                           Long listingId, Long requestId) {
        createNotification(userId, type, title, body, listingId, requestId, null);
    }

    /** Same as above, with a match score so notifications can be ordered by quality. */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void notifyUser(Long userId, NotificationType type, String title, String body,
                           Long listingId, Long requestId, Double score) {
        createNotification(userId, type, title, body, listingId, requestId, score);
    }

    private void createNotification(Long userId, NotificationType type, String title, String body,
                                    Long listingId, Long requestId, Double score) {
        try {
            createOnce(userId, type, title, body, listingId, requestId, score);
        } catch (RuntimeException first) {
            log.warn("Notification failed for user {}, retrying once: {}", userId, first.getMessage());
            try {
                createOnce(userId, type, title, body, listingId, requestId, score);
            } catch (RuntimeException second) {
                log.error("Notification abandoned for user {} ({}): {}", userId, type, second.getMessage());
            }
        }
    }

    private void createOnce(Long userId, NotificationType type, String title, String body,
                            Long listingId, Long requestId, Double score) {
        User user = userRepository.findById(userId).orElseThrow();
        Notification notification = new Notification();
        notification.setUser(user);
        notification.setType(type);
        notification.setTitle(title);
        notification.setBody(body);
        notification.setListingId(listingId);
        notification.setRequestId(requestId);
        if (requestId != null) {
            buyRequestRepository.findById(requestId)
                    .ifPresent(request -> notification.setRequestLabel(request.getKeywords()));
        }
        notification.setScore(score);
        notification.setCreatedAt(Instant.now());
        notificationRepository.save(notification);
    }

    /** Grouped inbox: newest request first, then best match score inside each request group. */
    @Transactional(readOnly = true)
    public PageResult<NotificationView> list(Long userId, int page, int size) {
        var result = notificationRepository.findByUserIdOrderByRequestAndScoreDesc(
                userId, PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 50)));
        List<NotificationView> views = result.getContent().stream()
                .map(row -> NotificationView.of((Notification) row[0], (ListingStatus) row[1]))
                .toList();
        return new PageResult<>(views, result.getNumber(), result.getSize(),
                result.getTotalElements(), result.getTotalPages());
    }

    @Transactional(readOnly = true)
    public List<NotificationView> latest(Long userId) {
        return notificationRepository.findForUserByPriority(userId, PageRequest.of(0, 5))
                .stream().map(NotificationView::of).toList();
    }

    @Transactional(readOnly = true)
    public long unreadCount(Long userId) {
        return notificationRepository.countByUserIdAndReadFalse(userId);
    }

    /** Returns the authoritative unread count so the caller does not need a second request. */
    @Transactional
    public long markRead(Long userId, Long notificationId) {
        notificationRepository.findById(notificationId)
                .filter(n -> n.getUser().getId().equals(userId))
                .ifPresent(n -> {
                    n.setRead(true);
                    notificationRepository.saveAndFlush(n);
                });
        return notificationRepository.countByUserIdAndReadFalse(userId);
    }

    /** Marks everything read and returns the authoritative unread count (always 0). */
    @Transactional
    public long markAllRead(Long userId) {
        notificationRepository.markAllRead(userId);
        return notificationRepository.countByUserIdAndReadFalse(userId);
    }

    /** Removes obsolete match notifications when a want-to-buy request is closed. */
    @Transactional
    public int deleteMatchNotifications(Long requestId) {
        return notificationRepository.deleteByRequestIdAndType(requestId, NotificationType.MATCH_FOUND);
    }

    @Transactional(readOnly = true)
    public boolean hasNotice(Long requestId, String title) {
        return notificationRepository.existsByRequestIdAndTitle(requestId, title);
    }

    @Transactional
    public int deleteMatchNotificationsOfClosedRequests() {
        return notificationRepository.deleteMatchNotificationsOfClosedRequests(
                NotificationType.MATCH_FOUND, RequestStatus.CLOSED);
    }

    /** One-time migration for notifications created before score/request-label columns existed. */
    @EventListener(ApplicationReadyEvent.class)
    @Transactional
    public void backfillLegacyNotifications() {
        try {
            int scores = 0;
            for (Notification notification
                    : notificationRepository.findByTypeAndScoreIsNull(NotificationType.MATCH_FOUND)) {
                String body = notification.getBody() == null ? "" : notification.getBody();
                Matcher matcher = LEGACY_SCORE.matcher(body);
                if (matcher.find()) {
                    notification.setScore(Double.valueOf(matcher.group(1)));
                    notificationRepository.save(notification);
                    scores++;
                }
            }
            if (scores > 0) {
                log.info("Backfilled match score on {} legacy notification(s)", scores);
            }

            int labels = 0;
            for (Notification notification
                    : notificationRepository.findByRequestIdIsNotNullAndRequestLabelIsNull()) {
                var request = buyRequestRepository.findById(notification.getRequestId()).orElse(null);
                if (request != null) {
                    notification.setRequestLabel(request.getKeywords());
                    notificationRepository.save(notification);
                    labels++;
                }
            }
            if (labels > 0) {
                log.info("Backfilled request label on {} legacy notification(s)", labels);
            }

            int stale = notificationRepository.deleteMatchNotificationsOfClosedRequests(
                    NotificationType.MATCH_FOUND, RequestStatus.CLOSED);
            if (stale > 0) {
                log.info("Removed {} match notification(s) for closed requests", stale);
            }
        } catch (RuntimeException ex) {
            log.error("Could not backfill legacy notification fields", ex);
        }
    }

    /** Called by the daily cleanup job: notifications are kept for 90 days. */
    @Transactional
    public int purgeExpired() {
        int removed = notificationRepository.deleteOlderThan(Instant.now().minus(RETENTION));
        if (removed > 0) {
            log.info("Purged {} notifications older than {} days", removed, RETENTION.toDays());
        }
        return removed;
    }
}
