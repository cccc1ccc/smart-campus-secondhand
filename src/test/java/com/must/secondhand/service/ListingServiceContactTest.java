package com.must.secondhand.service;

import com.must.secondhand.dto.ListingDetailView;
import com.must.secondhand.model.entity.Listing;
import com.must.secondhand.model.entity.User;
import com.must.secondhand.model.enums.Category;
import com.must.secondhand.model.enums.ItemCondition;
import com.must.secondhand.model.enums.ListingStatus;
import com.must.secondhand.repository.BuyRequestRepository;
import com.must.secondhand.repository.FavoriteRepository;
import com.must.secondhand.repository.ListingRepository;
import com.must.secondhand.repository.ListingStatusHistoryRepository;
import com.must.secondhand.repository.MatchRecordRepository;
import com.must.secondhand.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ListingServiceContactTest {

    private final ListingRepository listingRepository = mock(ListingRepository.class);
    private final ListingStatusHistoryRepository statusHistoryRepository = mock(ListingStatusHistoryRepository.class);
    private final FavoriteRepository favoriteRepository = mock(FavoriteRepository.class);
    private final ListingService listingService = new ListingService(
            listingRepository,
            mock(UserRepository.class),
            favoriteRepository,
            mock(MatchRecordRepository.class),
            statusHistoryRepository,
            mock(BuyRequestRepository.class),
            mock(MatchingService.class),
            mock(NotificationService.class));

    private Listing listing;

    @BeforeEach
    void setUp() {
        User seller = new User("Seller", "9000000000", "seller@example.test", "hash");
        seller.setId(2L);
        seller.setContact("  WeChat: seller_wechat  ");

        listing = new Listing();
        listing.setId(7L);
        listing.setSeller(seller);
        listing.setTitle("iPad");
        listing.setCategory(Category.ELECTRONICS);
        listing.setCondition(ItemCondition.LIKE_NEW);
        listing.setDescription("A tablet used for lecture notes.");
        listing.setPrice(new BigDecimal("1680.00"));
        listing.setStatus(ListingStatus.AVAILABLE);
        listing.setCreatedAt(Instant.now());
        listing.setUpdatedAt(Instant.now());

        when(listingRepository.findWithSellerById(7L)).thenReturn(Optional.of(listing));
        when(statusHistoryRepository.findByListingIdOrderByChangedAtAsc(7L)).thenReturn(List.of());
        when(favoriteRepository.countByListingId(7L)).thenReturn(0L);
    }

    @Test
    @DisplayName("A signed-in non-owner sees the seller's trimmed contact in the detail response")
    void signedInBuyerSeesContact() {
        ListingDetailView view = listingService.detail(7L, 3L);

        assertThat(view.owner()).isFalse();
        assertThat(view.listing().sellerContact()).isEqualTo("WeChat: seller_wechat");
    }

    @Test
    @DisplayName("Anonymous visitors do not receive the seller's contact")
    void anonymousDoesNotSeeContact() {
        ListingDetailView view = listingService.detail(7L, null);

        assertThat(view.listing().sellerContact()).isNull();
    }

    @Test
    @DisplayName("The owner sees their own contact to confirm what buyers will see")
    void ownerSeesOwnContact() {
        ListingDetailView view = listingService.detail(7L, 2L);

        assertThat(view.owner()).isTrue();
        assertThat(view.listing().sellerContact()).isEqualTo("WeChat: seller_wechat");
    }

    @Test
    @DisplayName("A blank contact stays null so the client can explain the alternative path")
    void blankContactBecomesNull() {
        listing.getSeller().setContact("   ");

        ListingDetailView view = listingService.detail(7L, 3L);

        assertThat(view.listing().sellerContact()).isNull();
    }

    @Test
    @DisplayName("A status transition takes the row lock instead of an unlocked read")
    void statusChangeLocksTheListingRow() {
        when(listingRepository.lockById(7L)).thenReturn(Optional.of(listing));
        when(listingRepository.save(any(Listing.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(favoriteRepository.findUserIdsByListingId(7L)).thenReturn(List.of());

        listingService.changeStatus(2L, 7L, ListingStatus.RESERVED);

        assertThat(listing.getStatus()).isEqualTo(ListingStatus.RESERVED);
        verify(listingRepository).lockById(7L);
        verify(listingRepository, never()).findWithSellerById(anyLong());
    }
}
