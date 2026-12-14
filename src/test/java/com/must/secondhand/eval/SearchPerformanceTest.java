package com.must.secondhand.eval;

import com.must.secondhand.common.PageResult;
import com.must.secondhand.dto.ListingView;
import com.must.secondhand.model.entity.Listing;
import com.must.secondhand.model.entity.User;
import com.must.secondhand.model.enums.Category;
import com.must.secondhand.model.enums.ItemCondition;
import com.must.secondhand.model.enums.ListingStatus;
import com.must.secondhand.repository.ListingRepository;
import com.must.secondhand.service.SearchService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.context.annotation.Import;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies the proposal's search target: filtered search under 2 s at 5,000 listings (PERF-1.2).
 *
 * <p>The test seeds 5,000 listings into an in-memory database, warms the query path, then times
 * 30 representative searches (keyword, category, budget, condition and sorting) and asserts the
 * 95th percentile stays below 2,000 ms. Timings are printed so the result can be captured for the
 * acceptance report.</p>
 */
@DataJpaTest(properties = "spring.jpa.properties.hibernate.jdbc.batch_size=100")
@Import(SearchService.class)
class SearchPerformanceTest {

    private static final int LISTINGS = 5000;
    private static final int MEASURED_RUNS = 30;

    private static final String[] KEYWORDS = {
            "usb", "textbook", "monitor", "desk", "wireless", "chair", "racket", "calculus"
    };
    private static final Category[] CATEGORIES = {
            Category.ELECTRONICS, Category.BOOKS, Category.FURNITURE, Category.SPORTS,
            Category.DAILY_SUPPLIES, Category.CLOTHING, Category.OTHER
    };
    private static final ItemCondition[] CONDITIONS = {
            ItemCondition.NEW, ItemCondition.LIKE_NEW, ItemCondition.GOOD, ItemCondition.FAIR
    };

    @Autowired
    private ListingRepository listingRepository;
    @Autowired
    private SearchService searchService;
    @Autowired
    private TestEntityManager entityManager;

    @Test
    @DisplayName("Filtered search P95 < 2 s over 5,000 listings")
    void searchP95IsUnderTwoSeconds() {
        seedListings();
        assertThat(listingRepository.count()).isEqualTo(LISTINGS);

        List<Runnable> queries = queries();

        // Warm-up: first queries load the persistence context and prepare statements.
        for (int i = 0; i < 6; i++) {
            queries.get(i % queries.size()).run();
        }

        long[] durations = new long[MEASURED_RUNS];
        for (int i = 0; i < MEASURED_RUNS; i++) {
            long start = System.nanoTime();
            queries.get(i % queries.size()).run();
            durations[i] = (System.nanoTime() - start) / 1_000_000L;
        }
        Arrays.sort(durations);
        long p50 = durations[MEASURED_RUNS / 2];
        long p95 = durations[(int) Math.ceil(MEASURED_RUNS * 0.95) - 1];
        long max = durations[MEASURED_RUNS - 1];

        System.out.printf("[PERF-1.2] listings=%d | runs=%d | P50=%d ms | P95=%d ms | max=%d ms%n",
                LISTINGS, MEASURED_RUNS, p50, p95, max);

        assertThat(p95).as("search P95 in milliseconds").isLessThan(2000L);
    }

    private void seedListings() {
        User seller = new User("Bulk Seller", "9000000500", "bulk@example.test", "hash");
        seller = entityManager.persistAndFlush(seller);
        Long sellerId = seller.getId();
        entityManager.clear();

        List<Listing> batch = new ArrayList<>(250);
        for (int i = 0; i < LISTINGS; i++) {
            User reference = entityManager.getEntityManager().getReference(User.class, sellerId);
            Listing listing = new Listing();
            listing.setSeller(reference);
            listing.setTitle("Item " + i + " " + KEYWORDS[i % KEYWORDS.length] + " " + (i % 97));
            listing.setCategory(CATEGORIES[i % CATEGORIES.length]);
            listing.setDescription("Campus listing number " + i + " with " + KEYWORDS[(i + 3) % KEYWORDS.length]
                    + " details, good for a semester and easy to carry.");
            listing.setCondition(CONDITIONS[i % CONDITIONS.length]);
            listing.setPrice(BigDecimal.valueOf(10 + (i % 900)));
            listing.setStatus(i % 50 == 0 ? ListingStatus.SOLD : ListingStatus.AVAILABLE);
            batch.add(listing);
            if (batch.size() == 250) {
                listingRepository.saveAll(batch);
                entityManager.flush();
                entityManager.clear();
                batch.clear();
            }
        }
        if (!batch.isEmpty()) {
            listingRepository.saveAll(batch);
            entityManager.flush();
            entityManager.clear();
        }
    }

    private List<Runnable> queries() {
        List<Runnable> queries = new ArrayList<>();
        queries.add(() -> assertPage(searchService.search("usb", null, null, null, null, "newest", 0, 20)));
        queries.add(() -> assertPage(searchService.search(null, Category.ELECTRONICS,
                BigDecimal.valueOf(50), BigDecimal.valueOf(500), List.of(ItemCondition.GOOD), "price_asc", 0, 20)));
        queries.add(() -> assertPage(searchService.search("textbook", Category.BOOKS,
                null, null, null, "price_desc", 0, 20)));
        queries.add(() -> assertPage(searchService.search(null, null,
                BigDecimal.valueOf(100), BigDecimal.valueOf(1000), null, "newest", 2, 20)));
        queries.add(() -> assertPage(searchService.search("monitor", Category.ELECTRONICS,
                null, null, List.of(ItemCondition.LIKE_NEW), "price_asc", 0, 20)));
        queries.add(() -> assertPage(searchService.search("desk", Category.FURNITURE,
                null, null, null, "newest", 0, 20)));
        return queries;
    }

    private void assertPage(PageResult<ListingView> page) {
        assertThat(page).isNotNull();
        assertThat(page.items()).hasSizeLessThanOrEqualTo(20);
    }
}
