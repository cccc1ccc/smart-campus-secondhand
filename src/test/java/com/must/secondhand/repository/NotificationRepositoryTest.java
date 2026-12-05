package com.must.secondhand.repository;

import com.must.secondhand.model.entity.Notification;
import com.must.secondhand.model.entity.User;
import com.must.secondhand.model.enums.NotificationType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.data.domain.PageRequest;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
class NotificationRepositoryTest {

    @Autowired
    private NotificationRepository notificationRepository;
    @Autowired
    private TestEntityManager entityManager;

    @Test
    @DisplayName("Inbox order is score descending, then newest first")
    void ordersByScoreThenTime() {
        User user = new User("Alice", "12400001", "alice@student.must.edu.mo", "hash");
        user.setCreatedAt(Instant.now());
        entityManager.persist(user);

        entityManager.persist(notification(user, 0.91, "2026-12-05T08:00:00Z"));
        entityManager.persist(notification(user, 0.71, "2026-12-05T10:00:00Z"));
        entityManager.persist(notification(user, 0.91, "2026-12-05T09:00:00Z"));
        entityManager.persist(notification(user, null, "2026-12-05T11:00:00Z"));
        entityManager.flush();
        entityManager.clear();

        var page = notificationRepository.findForUserByPriority(user.getId(), PageRequest.of(0, 10));

        assertThat(page.getContent()).extracting(Notification::getScore)
                .containsExactly(0.91, 0.91, 0.71, null);
        assertThat(page.getContent().get(0).getCreatedAt())
                .isAfter(page.getContent().get(1).getCreatedAt());
    }

    private Notification notification(User user, Double score, String createdAt) {
        Notification notification = new Notification();
        notification.setUser(user);
        notification.setType(score == null ? NotificationType.STATUS_CHANGED : NotificationType.MATCH_FOUND);
        notification.setTitle("Title");
        notification.setBody("Body");
        notification.setScore(score);
        notification.setCreatedAt(Instant.parse(createdAt));
        return notification;
    }
}
