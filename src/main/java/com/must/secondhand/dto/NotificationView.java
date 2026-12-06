package com.must.secondhand.dto;

import com.must.secondhand.model.entity.Notification;
import com.must.secondhand.model.enums.ListingStatus;
import com.must.secondhand.model.enums.NotificationType;

import java.time.Instant;

/** Notification entry shown in the bell dropdown and the notification page (REQ-8.1). */
public record NotificationView(
        Long id,
        NotificationType type,
        String title,
        String body,
        Long listingId,
        Long requestId,
        Double score,
        String requestLabel,
        ListingStatus listingStatus,
        boolean read,
        Instant createdAt
) {

    public static NotificationView of(Notification notification) {
        return of(notification, null);
    }

    public static NotificationView of(Notification notification, ListingStatus listingStatus) {
        return new NotificationView(
                notification.getId(),
                notification.getType(),
                notification.getTitle(),
                notification.getBody(),
                notification.getListingId(),
                notification.getRequestId(),
                notification.getScore(),
                notification.getRequestLabel(),
                listingStatus,
                notification.isRead(),
                notification.getCreatedAt());
    }
}
