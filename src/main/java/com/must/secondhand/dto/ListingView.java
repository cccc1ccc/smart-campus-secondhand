package com.must.secondhand.dto;

import com.must.secondhand.model.entity.Listing;
import com.must.secondhand.model.enums.ItemCondition;
import com.must.secondhand.model.enums.ListingStatus;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Read model of a listing. Only the seller's display name is exposed,
 * personal data stays private (SEC-1.2).
 *
 * <p>{@code matchCount} is filled only right after publishing: it lets the client warn the seller
 * when no active buyer request matched the new listing. Everywhere else it stays {@code null}.</p>
 */
public record ListingView(
        Long id,
        String title,
        String category,
        String categoryLabel,
        String description,
        String condition,
        String conditionLabel,
        BigDecimal price,
        ListingStatus status,
        String photoUrl,
        Long sellerId,
        String sellerName,
        Instant createdAt,
        Instant updatedAt,
        Instant soldAt,
        long favoriteCount,
        Integer matchCount,
        boolean hidden,
        /** Shown only in the detail response to signed-in users; null elsewhere and for anonymous callers. */
        String sellerContact
) {

    public static ListingView of(Listing listing) {
        return of(listing, 0L);
    }

    public static ListingView of(Listing listing, long favoriteCount) {
        return of(listing, favoriteCount, null);
    }

    public static ListingView of(Listing listing, long favoriteCount, Integer matchCount) {
        return of(listing, favoriteCount, matchCount, null);
    }

    public static ListingView of(Listing listing, long favoriteCount, Integer matchCount,
                                 String sellerContact) {
        ItemCondition condition = listing.getCondition();
        return new ListingView(
                listing.getId(),
                listing.getTitle(),
                listing.getCategory().name(),
                listing.getCategory().getLabel(),
                listing.getDescription(),
                condition == null ? null : condition.name(),
                condition == null ? null : condition.getLabel(),
                listing.getPrice(),
                listing.getStatus(),
                listing.getPhotoUrl(),
                listing.getSeller().getId(),
                listing.getSeller().getName(),
                listing.getCreatedAt(),
                listing.getUpdatedAt(),
                listing.getSoldAt(),
                favoriteCount,
                matchCount,
                listing.isHidden(),
                sellerContact);
    }
}
