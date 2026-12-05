package com.must.secondhand.repository;

import com.must.secondhand.model.entity.Notification;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;

public interface NotificationRepository extends JpaRepository<Notification, Long> {

    /**
     * Match notifications are ranked by score first, newest second. Status and price
     * notifications have no score, so coalesce keeps them below scored matches.
     */
    @Query(value = """
            select n from Notification n
            where n.user.id = :userId
            order by coalesce(n.score, 0) desc, n.createdAt desc
            """,
            countQuery = "select count(n) from Notification n where n.user.id = :userId")
    Page<Notification> findForUserByPriority(@Param("userId") Long userId, Pageable pageable);

    long countByUserIdAndReadFalse(Long userId);

    @Modifying
    @Query("update Notification n set n.read = true where n.user.id = :userId and n.read = false")
    int markAllRead(@Param("userId") Long userId);

    @Modifying
    @Query("delete from Notification n where n.createdAt < :cutoff")
    int deleteOlderThan(@Param("cutoff") Instant cutoff);

    @Modifying
    @Query("delete from Notification n where n.user.id = :userId")
    int deleteByUserId(@Param("userId") Long userId);
}
