package com.must.secondhand.repository;

import com.must.secondhand.model.entity.Notification;
import com.must.secondhand.model.enums.NotificationType;
import com.must.secondhand.model.enums.RequestStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;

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

    /** Group by want-to-buy request (newest request first), then highest score first. */
    @Query("select n, l.status from Notification n left join Listing l on n.listingId = l.id " +
            "where n.user.id = :userId " +
            "order by coalesce(n.requestId, 0) desc, coalesce(n.score, -1) desc, n.createdAt desc")
    Page<Object[]> findByUserIdOrderByRequestAndScoreDesc(@Param("userId") Long userId, Pageable pageable);

    List<Notification> findByTypeAndScoreIsNull(NotificationType type);

    List<Notification> findByRequestIdIsNotNullAndRequestLabelIsNull();

    int deleteByRequestIdAndType(Long requestId, NotificationType type);

    @Modifying
    @Query("delete from Notification n where n.type = :type " +
            "and n.requestId in (select r.id from BuyRequest r where r.status = :status)")
    int deleteMatchNotificationsOfClosedRequests(@Param("type") NotificationType type,
                                                 @Param("status") RequestStatus status);

    boolean existsByRequestIdAndTitle(Long requestId, String title);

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

    /** Admin moderation: a deleted listing must not leave dead notification links. */
    @Modifying
    @Query("delete from Notification n where n.listingId = :listingId")
    int deleteByListingId(@Param("listingId") Long listingId);
}
