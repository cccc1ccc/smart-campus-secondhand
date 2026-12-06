package com.must.secondhand.service;

import com.must.secondhand.model.entity.BuyRequest;
import com.must.secondhand.model.entity.Listing;
import com.must.secondhand.model.entity.MatchRecord;
import com.must.secondhand.model.entity.User;
import com.must.secondhand.model.enums.Category;
import com.must.secondhand.model.enums.ItemCondition;
import com.must.secondhand.model.enums.ListingStatus;
import com.must.secondhand.model.enums.MatchStatus;
import com.must.secondhand.model.enums.NotificationType;
import com.must.secondhand.model.enums.RequestStatus;
import com.must.secondhand.repository.BuyRequestRepository;
import com.must.secondhand.repository.ListingRepository;
import com.must.secondhand.repository.MatchRecordRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** Unit tests of the matching rule documented in REQ-5.1. */
@ExtendWith(MockitoExtension.class)
class MatchingServiceTest {

    @Mock
    private ListingRepository listingRepository;
    @Mock
    private BuyRequestRepository buyRequestRepository;
    @Mock
    private MatchRecordRepository matchRecordRepository;
    @Mock
    private NotificationService notificationService;

    private MatchingService matchingService;

    @BeforeEach
    void setUp() {
        matchingService = new MatchingService(listingRepository, buyRequestRepository,
                matchRecordRepository, notificationService);
    }

    private Listing listing(String title, Category category, ItemCondition condition, String price,
                            ListingStatus status) {
        User seller = new User("Seller", "1240000001", "seller@student.must.edu.mo", "hash");
        seller.setId(1L);
        Listing listing = new Listing();
        listing.setId(10L);
        listing.setSeller(seller);
        listing.setTitle(title);
        listing.setDescription("Used one semester at MUST, pick up at Block R.");
        listing.setCategory(category);
        listing.setCondition(condition);
        listing.setPrice(new BigDecimal(price));
        listing.setStatus(status);
        return listing;
    }

    private BuyRequest request(String keywords, Category category, String min, String max,
                               ItemCondition acceptable) {
        User buyer = new User("Buyer", "1240000002", "buyer@student.must.edu.mo", "hash");
        buyer.setId(2L);
        BuyRequest request = new BuyRequest();
        request.setId(20L);
        request.setBuyer(buyer);
        request.setKeywords(keywords);
        request.setCategory(category);
        request.setMinBudget(new BigDecimal(min));
        request.setMaxBudget(new BigDecimal(max));
        request.setAcceptableCondition(acceptable);
        request.setStatus(RequestStatus.ACTIVE);
        return request;
    }

    private Listing simpleListing(ItemCondition condition) {
        Listing listing = listing("monitor", Category.ELECTRONICS, condition, "800", ListingStatus.AVAILABLE);
        listing.setDescription("");
        return listing;
    }

    private BuyRequest simpleRequest(ItemCondition acceptable) {
        return request("monitor", Category.ELECTRONICS, "600", "900", acceptable);
    }

    @Test
    @DisplayName("A qualifying pair exposes every exact rounded sub-score")
    void qualifyFullMatch() {
        Listing listing = listing("24-inch IPS Monitor 75Hz HDMI", Category.ELECTRONICS,
                ItemCondition.LIKE_NEW, "800", ListingStatus.AVAILABLE);
        BuyRequest request = request("monitor 24 inch hdmi ips", Category.ELECTRONICS, "600", "900",
                ItemCondition.GOOD);

        MatchingService.PairScore score = matchingService.score(listing, request).orElseThrow();

        assertThat(score.category()).isEqualTo(1.0);
        assertThat(score.price()).isEqualTo(1.0);
        assertThat(score.condition()).isEqualTo(0.75);
        assertThat(score.keyword()).isEqualTo(0.846);
        assertThat(score.total()).isEqualTo(0.938);
    }

    @Test
    @DisplayName("Different categories never match")
    void rejectDifferentCategory() {
        Listing listing = listing("Yoga Mat 6mm", Category.SPORTS, ItemCondition.GOOD, "60",
                ListingStatus.AVAILABLE);
        BuyRequest request = request("monitor 24 inch hdmi", Category.ELECTRONICS, "600", "900",
                ItemCondition.GOOD);

        assertThat(matchingService.score(listing, request)).isEmpty();
    }

    @Test
    @DisplayName("Category is a hard gate even when all text matches")
    void rejectDifferentCategoryWithMatchingText() {
        Listing listing = listing("monitor", Category.SPORTS, ItemCondition.GOOD, "800",
                ListingStatus.AVAILABLE);
        listing.setDescription("");
        BuyRequest request = simpleRequest(ItemCondition.GOOD);

        assertThat(matchingService.score(listing, request)).isEmpty();
    }

    @Test
    @DisplayName("A price 0.01 above the budget is rejected")
    void rejectPriceAboveBudget() {
        Listing listing = listing("24-inch IPS Monitor 75Hz HDMI", Category.ELECTRONICS,
                ItemCondition.GOOD, "900.01", ListingStatus.AVAILABLE);
        BuyRequest request = request("monitor 24 inch hdmi", Category.ELECTRONICS, "600", "900",
                ItemCondition.GOOD);

        assertThat(matchingService.score(listing, request)).isEmpty();
    }

    @Test
    @DisplayName("A price 0.01 below the budget is rejected")
    void rejectPriceBelowBudget() {
        Listing listing = listing("24-inch IPS Monitor 75Hz HDMI", Category.ELECTRONICS,
                ItemCondition.GOOD, "599.99", ListingStatus.AVAILABLE);
        BuyRequest request = request("monitor 24 inch hdmi", Category.ELECTRONICS, "600", "900",
                ItemCondition.GOOD);

        assertThat(matchingService.score(listing, request)).isEmpty();
    }

    @Test
    @DisplayName("Both budget endpoints are inclusive")
    void budgetBoundariesAreInclusive() {
        BuyRequest request = simpleRequest(ItemCondition.GOOD);

        Listing minimum = simpleListing(ItemCondition.GOOD);
        minimum.setPrice(new BigDecimal("600.00"));
        Listing maximum = simpleListing(ItemCondition.GOOD);
        maximum.setPrice(new BigDecimal("900.00"));

        assertThat(matchingService.score(minimum, request)).isPresent();
        assertThat(matchingService.score(maximum, request)).isPresent();
    }

    @Test
    @DisplayName("A condition worse than the buyer accepts is rejected")
    void rejectWorseCondition() {
        Listing listing = listing("24-inch IPS Monitor 75Hz HDMI", Category.ELECTRONICS,
                ItemCondition.FAIR, "800", ListingStatus.AVAILABLE);
        BuyRequest request = request("monitor 24 inch hdmi", Category.ELECTRONICS, "600", "900",
                ItemCondition.LIKE_NEW);

        assertThat(matchingService.score(listing, request)).isEmpty();
    }

    @Test
    @DisplayName("Weak keyword similarity is rejected even when category and price fit")
    void rejectWeakKeywords() {
        Listing listing = listing("Electric Kettle 1.5L", Category.ELECTRONICS,
                ItemCondition.GOOD, "800", ListingStatus.AVAILABLE);
        BuyRequest request = request("monitor 24 inch hdmi ips", Category.ELECTRONICS, "600", "900",
                ItemCondition.GOOD);

        assertThat(matchingService.score(listing, request)).isEmpty();
    }

    @Test
    @DisplayName("Only available listings match; reserved and sold listings are rejected")
    void rejectNonAvailableListing() {
        BuyRequest request = request("monitor 24 inch hdmi", Category.ELECTRONICS, "600", "900",
                ItemCondition.GOOD);
        Listing available = listing("24-inch IPS Monitor 75Hz HDMI", Category.ELECTRONICS,
                ItemCondition.GOOD, "800", ListingStatus.AVAILABLE);
        Listing reserved = listing("24-inch IPS Monitor 75Hz HDMI", Category.ELECTRONICS,
                ItemCondition.GOOD, "800", ListingStatus.RESERVED);
        Listing sold = listing("24-inch IPS Monitor 75Hz HDMI", Category.ELECTRONICS,
                ItemCondition.GOOD, "800", ListingStatus.SOLD);

        assertThat(matchingService.score(available, request)).isPresent();
        assertThat(matchingService.score(reserved, request)).isEmpty();
        assertThat(matchingService.score(sold, request)).isEmpty();
    }

    @Test
    @DisplayName("Only active requests match")
    void rejectClosedRequest() {
        Listing listing = simpleListing(ItemCondition.GOOD);
        BuyRequest request = simpleRequest(ItemCondition.GOOD);

        assertThat(matchingService.score(listing, request)).isPresent();
        request.setStatus(RequestStatus.CLOSED);
        assertThat(matchingService.score(listing, request)).isEmpty();
    }

    @Test
    @DisplayName("A better condition than required has an exact lower score")
    void conditionGapReducesScore() {
        BuyRequest request = request("monitor 24 inch hdmi", Category.ELECTRONICS, "600", "900",
                ItemCondition.FAIR);
        Listing exact = listing("24-inch IPS Monitor 75Hz HDMI", Category.ELECTRONICS,
                ItemCondition.FAIR, "800", ListingStatus.AVAILABLE);
        Listing better = listing("24-inch IPS Monitor 75Hz HDMI", Category.ELECTRONICS,
                ItemCondition.NEW, "800", ListingStatus.AVAILABLE);

        MatchingService.PairScore exactScore = matchingService.score(exact, request).orElseThrow();
        MatchingService.PairScore betterScore = matchingService.score(better, request).orElseThrow();

        assertThat(exactScore.condition()).isEqualTo(1.0);
        assertThat(exactScore.total()).isEqualTo(1.0);
        assertThat(betterScore.condition()).isEqualTo(0.25);
        assertThat(betterScore.total()).isEqualTo(0.813);
    }

    @Test
    @DisplayName("Every legal condition pair has its exact sub-score and rounded total")
    void conditionMatrixScoresEveryCombination() {
        ItemCondition[] conditions = ItemCondition.values();
        double[][] expectedConditions = {
                {1.0, 0.75, 0.5, 0.25},
                {0.0, 1.0, 0.75, 0.5},
                {0.0, 0.0, 1.0, 0.75},
                {0.0, 0.0, 0.0, 1.0}
        };
        double[][] expectedTotals = {
                {1.0, 0.938, 0.875, 0.813},
                {0.0, 1.0, 0.938, 0.875},
                {0.0, 0.0, 1.0, 0.938},
                {0.0, 0.0, 0.0, 1.0}
        };

        for (int listingIndex = 0; listingIndex < conditions.length; listingIndex++) {
            for (int acceptedIndex = 0; acceptedIndex < conditions.length; acceptedIndex++) {
                Listing listing = simpleListing(conditions[listingIndex]);
                BuyRequest request = simpleRequest(conditions[acceptedIndex]);
                Optional<MatchingService.PairScore> result = matchingService.score(listing, request);
                String context = "listing=" + conditions[listingIndex] + ", accepted=" + conditions[acceptedIndex];
                if (listingIndex <= acceptedIndex) {
                    MatchingService.PairScore score = result.orElseThrow();
                    assertThat(score.condition()).as(context).isEqualTo(expectedConditions[listingIndex][acceptedIndex]);
                    assertThat(score.total()).as(context).isEqualTo(expectedTotals[listingIndex][acceptedIndex]);
                } else {
                    assertThat(result).as(context).isEmpty();
                }
            }
        }
    }

    @Test
    @DisplayName("Keyword scores immediately below and exactly at the threshold follow the gate")
    void keywordThresholdBoundary() {
        Listing belowListing = simpleListing(ItemCondition.NEW);
        belowListing.setTitle("alpha beta");
        BuyRequest belowRequest = request("alpha gamma delta epsilon zeta", Category.ELECTRONICS,
                "600", "900", ItemCondition.NEW);

        Listing atListing = simpleListing(ItemCondition.NEW);
        atListing.setTitle("alpha alphabet beta gamma delta");
        BuyRequest atRequest = request("alpha alph one two three", Category.ELECTRONICS,
                "600", "900", ItemCondition.NEW);

        assertThat(matchingService.score(belowListing, belowRequest)).isEmpty();
        MatchingService.PairScore atThreshold = matchingService.score(atListing, atRequest).orElseThrow();
        assertThat(atThreshold.keyword()).isEqualTo(0.3);
        assertThat(atThreshold.total()).isEqualTo(1.0);
    }

    @Test
    @DisplayName("Null requirements do not add a keyword")
    void nullRequirementsAreIgnored() {
        Listing listing = simpleListing(ItemCondition.GOOD);
        BuyRequest request = simpleRequest(ItemCondition.GOOD);
        request.setRequirements(null);

        MatchingService.PairScore score = matchingService.score(listing, request).orElseThrow();

        assertThat(score.keyword()).isEqualTo(1.0);
        assertThat(score.total()).isEqualTo(1.0);
    }

    @Test
    @DisplayName("Running for a listing saves all match fields and notifies both users")
    void runForListingCreatesMatch() {
        Listing listing = simpleListing(ItemCondition.GOOD);
        BuyRequest request = simpleRequest(ItemCondition.GOOD);
        when(listingRepository.findWithSellerById(10L)).thenReturn(Optional.of(listing));
        when(buyRequestRepository.findByStatusAndCategory(RequestStatus.ACTIVE, Category.ELECTRONICS))
                .thenReturn(List.of(request));
        when(matchRecordRepository.findByListingIdAndRequestId(10L, 20L)).thenReturn(Optional.empty());

        matchingService.runForListing(listing);

        ArgumentCaptor<MatchRecord> captor = ArgumentCaptor.forClass(MatchRecord.class);
        verify(matchRecordRepository).save(captor.capture());
        MatchRecord match = captor.getValue();
        assertThat(match.getListing()).isSameAs(listing);
        assertThat(match.getRequest()).isSameAs(request);
        assertThat(match.getScore()).isEqualTo(1.0);
        assertThat(match.getCategoryScore()).isEqualTo(1.0);
        assertThat(match.getPriceScore()).isEqualTo(1.0);
        assertThat(match.getConditionScore()).isEqualTo(1.0);
        assertThat(match.getKeywordScore()).isEqualTo(1.0);
        assertThat(match.getStatus()).isEqualTo(MatchStatus.OPEN);
        verify(notificationService).notifyUser(eq(2L), eq(NotificationType.MATCH_FOUND),
                eq("New match for your request"), anyString(), eq(10L), eq(20L), eq(1.0));
        verify(notificationService).notifyUser(eq(1L), eq(NotificationType.MATCH_FOUND),
                eq("A buyer is looking for your item"), anyString(), eq(10L), eq(20L), eq(1.0));
        ArgumentCaptor<String> bodies = ArgumentCaptor.forClass(String.class);
        verify(notificationService, times(2)).notifyUser(anyLong(), eq(NotificationType.MATCH_FOUND),
                anyString(), bodies.capture(), eq(10L), eq(20L), eq(1.0));
        assertThat(bodies.getAllValues()).allMatch(body -> body.contains("score 1.00"));
    }

    @Test
    @DisplayName("Running for a request reopens and updates an existing match without notifying")
    void runForRequestReopensExistingMatch() {
        Listing listing = simpleListing(ItemCondition.GOOD);
        BuyRequest request = simpleRequest(ItemCondition.GOOD);
        MatchRecord existing = new MatchRecord();
        existing.setListing(listing);
        existing.setRequest(request);
        existing.setStatus(MatchStatus.CLOSED);
        existing.setUpdatedAt(Instant.now().minusSeconds(60));
        Instant previousUpdate = existing.getUpdatedAt();
        when(buyRequestRepository.findById(20L)).thenReturn(Optional.of(request));
        when(listingRepository.findByStatusAndCategory(ListingStatus.AVAILABLE, Category.ELECTRONICS))
                .thenReturn(List.of(listing));
        when(matchRecordRepository.findByListingIdAndRequestId(10L, 20L)).thenReturn(Optional.of(existing));

        matchingService.runForRequest(request);

        assertThat(existing.getStatus()).isEqualTo(MatchStatus.OPEN);
        assertThat(existing.getScore()).isEqualTo(1.0);
        assertThat(existing.getCategoryScore()).isEqualTo(1.0);
        assertThat(existing.getPriceScore()).isEqualTo(1.0);
        assertThat(existing.getConditionScore()).isEqualTo(1.0);
        assertThat(existing.getKeywordScore()).isEqualTo(1.0);
        assertThat(existing.getUpdatedAt()).isAfter(previousUpdate);
        verify(matchRecordRepository).save(existing);
        verifyNoInteractions(notificationService);
    }

    @Test
    @DisplayName("Closing listing matches updates timestamps and can notify the buyer")
    void closeMatchesOfListingClosesAndNotifies() {
        Listing listing = simpleListing(ItemCondition.GOOD);
        listing.setStatus(ListingStatus.SOLD);
        BuyRequest request = simpleRequest(ItemCondition.GOOD);
        MatchRecord match = new MatchRecord();
        match.setListing(listing);
        match.setRequest(request);
        match.setStatus(MatchStatus.OPEN);
        match.setUpdatedAt(Instant.now().minusSeconds(60));
        Instant previousUpdate = match.getUpdatedAt();
        when(matchRecordRepository.findByListingIdAndStatus(10L, MatchStatus.OPEN)).thenReturn(List.of(match));

        matchingService.closeMatchesOfListing(10L, true);

        assertThat(match.getStatus()).isEqualTo(MatchStatus.CLOSED);
        assertThat(match.getUpdatedAt()).isAfter(previousUpdate);
        verify(matchRecordRepository).save(match);
        verify(notificationService).notifyUser(eq(2L), eq(NotificationType.STATUS_CHANGED),
                eq("A matched item is no longer available"), anyString(), eq(10L), eq(20L));
    }

    @Test
    @DisplayName("Closing request matches does not notify anyone")
    void closeMatchesOfRequestClosesWithoutNotification() {
        MatchRecord match = new MatchRecord();
        match.setStatus(MatchStatus.OPEN);
        match.setUpdatedAt(Instant.now().minusSeconds(60));
        Instant previousUpdate = match.getUpdatedAt();
        when(matchRecordRepository.findByRequestIdAndStatus(20L, MatchStatus.OPEN)).thenReturn(List.of(match));

        matchingService.closeMatchesOfRequest(20L);

        assertThat(match.getStatus()).isEqualTo(MatchStatus.CLOSED);
        assertThat(match.getUpdatedAt()).isAfter(previousUpdate);
        verify(matchRecordRepository).save(match);
        verifyNoInteractions(notificationService);
    }

    @Test
    @DisplayName("A buyer closing a request notifies the seller and clears obsolete match notices")
    void buyerClosingRequestNotifiesSellerAndClearsNotices() {
        Listing listing = simpleListing(ItemCondition.GOOD);
        listing.setId(10L);
        BuyRequest request = simpleRequest(ItemCondition.GOOD);
        request.setId(20L);
        MatchRecord match = new MatchRecord();
        match.setListing(listing);
        match.setRequest(request);
        match.setStatus(MatchStatus.OPEN);
        match.setUpdatedAt(Instant.now().minusSeconds(60));
        when(matchRecordRepository.findByRequestIdAndStatus(20L, MatchStatus.OPEN)).thenReturn(List.of(match));

        matchingService.closeMatchesOfRequest(20L, true);

        assertThat(match.getStatus()).isEqualTo(MatchStatus.CLOSED);
        verify(matchRecordRepository).save(match);
        verify(notificationService).notifyUser(eq(listing.getSeller().getId()),
                eq(NotificationType.STATUS_CHANGED), eq("Buyer closed their request"), anyString(), eq(10L), eq(20L));
        verify(notificationService).deleteMatchNotifications(20L);
    }

    @Test
    @DisplayName("Missing listings and requests are ignored without side effects")
    void missingEntitiesAreIgnored() {
        Listing listing = simpleListing(ItemCondition.GOOD);
        BuyRequest request = simpleRequest(ItemCondition.GOOD);
        when(listingRepository.findWithSellerById(10L)).thenReturn(Optional.empty());
        when(buyRequestRepository.findById(20L)).thenReturn(Optional.empty());

        matchingService.runForListing(listing);
        matchingService.runForRequest(request);

        verifyNoInteractions(matchRecordRepository, notificationService);
    }

    @Test
    @DisplayName("Unavailable listings close their open matches without notifying")
    void unavailableListingClosesMatches() {
        Listing listing = simpleListing(ItemCondition.GOOD);
        listing.setStatus(ListingStatus.SOLD);
        MatchRecord match = new MatchRecord();
        match.setStatus(MatchStatus.OPEN);
        when(listingRepository.findWithSellerById(10L)).thenReturn(Optional.of(listing));
        when(matchRecordRepository.findByListingIdAndStatus(10L, MatchStatus.OPEN))
                .thenReturn(List.of(match));

        matchingService.runForListing(listing);

        assertThat(match.getStatus()).isEqualTo(MatchStatus.CLOSED);
        verify(matchRecordRepository).save(match);
        verifyNoInteractions(buyRequestRepository, notificationService);
    }

    @Test
    @DisplayName("Closed requests close their open matches without notifying")
    void closedRequestClosesMatches() {
        BuyRequest request = simpleRequest(ItemCondition.GOOD);
        request.setStatus(RequestStatus.CLOSED);
        MatchRecord match = new MatchRecord();
        match.setStatus(MatchStatus.OPEN);
        when(buyRequestRepository.findById(20L)).thenReturn(Optional.of(request));
        when(matchRecordRepository.findByRequestIdAndStatus(20L, MatchStatus.OPEN))
                .thenReturn(List.of(match));

        matchingService.runForRequest(request);

        assertThat(match.getStatus()).isEqualTo(MatchStatus.CLOSED);
        verify(matchRecordRepository).save(match);
        verifyNoInteractions(listingRepository, notificationService);
    }

    @Test
    @DisplayName("Closing listing matches can skip buyer notifications")
    void closeListingMatchesWithoutNotifications() {
        MatchRecord match = new MatchRecord();
        match.setStatus(MatchStatus.OPEN);
        when(matchRecordRepository.findByListingIdAndStatus(10L, MatchStatus.OPEN))
                .thenReturn(List.of(match));

        matchingService.closeMatchesOfListing(10L, false);

        assertThat(match.getStatus()).isEqualTo(MatchStatus.CLOSED);
        verifyNoInteractions(notificationService);
    }

    @Test
    @DisplayName("The scheduled run counts new matches and stays silent")
    void runAllCountsNewMatchesWithoutNotifying() {
        Listing listing = simpleListing(ItemCondition.GOOD);
        BuyRequest request = simpleRequest(ItemCondition.GOOD);
        when(listingRepository.findRecentActive(eq(ListingStatus.AVAILABLE), any(Instant.class)))
                .thenReturn(List.of(listing));
        when(buyRequestRepository.findRecentActive(eq(RequestStatus.ACTIVE), any(Instant.class)))
                .thenReturn(List.of(request));
        when(matchRecordRepository.findByListingIdAndRequestId(10L, 20L)).thenReturn(Optional.empty());

        int created = matchingService.runAll();

        assertThat(created).isEqualTo(1);
        verify(matchRecordRepository).save(any(MatchRecord.class));
        verifyNoInteractions(notificationService);
    }

    @Test
    @DisplayName("The scheduled run does not count an existing match again")
    void runAllDoesNotCountExistingMatch() {
        Listing listing = simpleListing(ItemCondition.GOOD);
        BuyRequest request = simpleRequest(ItemCondition.GOOD);
        MatchRecord existing = new MatchRecord();
        existing.setListing(listing);
        existing.setRequest(request);
        existing.setStatus(MatchStatus.OPEN);
        when(listingRepository.findRecentActive(eq(ListingStatus.AVAILABLE), any(Instant.class)))
                .thenReturn(List.of(listing));
        when(buyRequestRepository.findRecentActive(eq(RequestStatus.ACTIVE), any(Instant.class)))
                .thenReturn(List.of(request));
        when(matchRecordRepository.findByListingIdAndRequestId(10L, 20L))
                .thenReturn(Optional.of(existing));

        int created = matchingService.runAll();

        assertThat(created).isZero();
        verify(matchRecordRepository).save(existing);
        verifyNoInteractions(notificationService);
    }
}
