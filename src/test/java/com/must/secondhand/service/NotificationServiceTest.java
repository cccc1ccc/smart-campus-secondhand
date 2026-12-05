package com.must.secondhand.service;

import com.must.secondhand.common.PageResult;
import com.must.secondhand.dto.NotificationView;
import com.must.secondhand.model.entity.Notification;
import com.must.secondhand.model.entity.User;
import com.must.secondhand.model.enums.NotificationType;
import com.must.secondhand.repository.NotificationRepository;
import com.must.secondhand.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class NotificationServiceTest {

    @Mock
    private NotificationRepository notificationRepository;
    @Mock
    private UserRepository userRepository;

    private NotificationService notificationService;
    private User user;

    @BeforeEach
    void setUp() {
        notificationService = new NotificationService(notificationRepository, userRepository);
        user = new User("Alice", "12400001", "alice@student.must.edu.mo", "hash");
        user.setId(7L);
    }

    private Notification notification(Long id, boolean read, Double score, Instant createdAt) {
        Notification notification = new Notification();
        notification.setId(id);
        notification.setUser(user);
        notification.setType(NotificationType.MATCH_FOUND);
        notification.setTitle("Match");
        notification.setBody("Body");
        notification.setRead(read);
        notification.setScore(score);
        notification.setCreatedAt(createdAt);
        return notification;
    }

    @Test
    @DisplayName("Marking one notification read returns the remaining unread count")
    void markReadReturnsRemainingCount() {
        Notification item = notification(1L, false, 0.95, Instant.now());
        when(notificationRepository.findById(1L)).thenReturn(Optional.of(item));
        when(notificationRepository.countByUserIdAndReadFalse(7L)).thenReturn(31L);

        long unread = notificationService.markRead(7L, 1L);

        assertThat(unread).isEqualTo(31L);
        assertThat(item.isRead()).isTrue();
        verify(notificationRepository).saveAndFlush(item);
    }

    @Test
    @DisplayName("A user cannot mark another user's notification read")
    void markReadRejectsAnotherOwner() {
        User other = new User("Bob", "12400002", "bob@student.must.edu.mo", "hash");
        other.setId(8L);
        Notification item = notification(1L, false, 0.95, Instant.now());
        item.setUser(other);
        when(notificationRepository.findById(1L)).thenReturn(Optional.of(item));
        when(notificationRepository.countByUserIdAndReadFalse(7L)).thenReturn(5L);

        long unread = notificationService.markRead(7L, 1L);

        assertThat(unread).isEqualTo(5L);
        assertThat(item.isRead()).isFalse();
        verify(notificationRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("Mark all read reports zero unread")
    void markAllReadReportsZero() {
        assertThat(notificationService.markAllRead(7L)).isZero();
        verify(notificationRepository).markAllRead(7L);
    }

    @Test
    @DisplayName("The inbox uses priority order and keeps the match score")
    void listUsesPriorityOrderAndKeepsScore() {
        Notification high = notification(2L, false, 0.99, Instant.parse("2026-12-05T08:00:00Z"));
        Notification low = notification(1L, true, 0.72, Instant.parse("2026-12-05T09:00:00Z"));
        when(notificationRepository.findForUserByPriority(7L, PageRequest.of(0, 50)))
                .thenReturn(new PageImpl<>(List.of(high, low), PageRequest.of(0, 50), 2));

        PageResult<NotificationView> result = notificationService.list(7L, 0, 99);

        assertThat(result.items()).extracting(NotificationView::score).containsExactly(0.99, 0.72);
        assertThat(result.items()).extracting(NotificationView::read).containsExactly(false, true);
        assertThat(result.total()).isEqualTo(2);
        verify(notificationRepository).findForUserByPriority(7L, PageRequest.of(0, 50));
    }

    @Test
    @DisplayName("Match notifications persist their score; other events stay unscored")
    void notifyUserStoresOptionalScore() {
        when(userRepository.findById(7L)).thenReturn(Optional.of(user));

        notificationService.notifyUser(7L, NotificationType.MATCH_FOUND, "Match", "Body", 10L, 20L, 0.93);
        notificationService.notifyUser(7L, NotificationType.STATUS_CHANGED, "Changed", "Body", 10L, 20L);

        ArgumentCaptor<Notification> saved = ArgumentCaptor.forClass(Notification.class);
        verify(notificationRepository, org.mockito.Mockito.times(2)).save(saved.capture());
        assertThat(saved.getAllValues()).extracting(Notification::getScore)
                .containsExactly(0.93, null);
    }
}
