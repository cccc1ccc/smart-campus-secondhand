package com.must.secondhand.eval;

import com.must.secondhand.model.entity.BuyRequest;
import com.must.secondhand.model.entity.Listing;
import com.must.secondhand.model.entity.User;
import com.must.secondhand.model.enums.Category;
import com.must.secondhand.model.enums.ItemCondition;
import com.must.secondhand.model.enums.ListingStatus;
import com.must.secondhand.model.enums.RequestStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * The 50 labelled request groups used to evaluate the matching rule (URS F5).
 *
 * <p>Each group is one buyer request with seven candidate listings: four that a human would call
 * relevant (three strong, one with a thin description) and three plausible but wrong ones (two
 * near-misses in the same category that share a generic token, one in another category). The
 * dataset is generated from a fixed seed, so the same benchmark runs on every machine and the
 * measured recall / top-3 precision can be compared across commits.</p>
 */
public final class EvalDataset {

    /** A candidate listing together with the human label used as ground truth. */
    public record Candidate(Listing listing, boolean relevant) {
    }

    /** One buyer request and all listings the engine must rank for it. */
    public record Group(BuyRequest request, List<Candidate> candidates) {
    }

    private record Item(String noun, String[] attributes) {
    }

    private static final Item[] ELECTRONICS = {
            new Item("wireless mouse", new String[]{"wireless", "usb", "silent"}),
            new Item("ips monitor", new String[]{"24 inch", "hdmi", "1080p"}),
            new Item("mechanical keyboard", new String[]{"rgb", "blue switch", "usb"}),
            new Item("noise cancelling headphones", new String[]{"bluetooth", "over ear", "black"}),
            new Item("usb c hub", new String[]{"hdmi", "pd charging", "aluminium"}),
            new Item("laptop stand", new String[]{"aluminium", "adjustable", "portable"})
    };

    private static final Item[] BOOKS = {
            new Item("calculus textbook", new String[]{"stewart", "eighth edition", "hardcover"}),
            new Item("algorithm textbook", new String[]{"clrs", "third edition", "hardcover"}),
            new Item("linear algebra textbook", new String[]{"lay", "fifth edition", "paperback"}),
            new Item("economics textbook", new String[]{"mankiw", "tenth edition", "paperback"})
    };

    private static final Item[] FURNITURE = {
            new Item("desk lamp", new String[]{"led", "adjustable", "white"}),
            new Item("office chair", new String[]{"mesh", "adjustable", "black"}),
            new Item("bookshelf", new String[]{"wooden", "five tier", "white"}),
            new Item("storage drawer", new String[]{"plastic", "three tier", "grey"})
    };

    private static final Item[] SPORTS = {
            new Item("yoga mat", new String[]{"non slip", "thick", "purple"}),
            new Item("badminton racket", new String[]{"carbon", "lightweight", "yonex"}),
            new Item("dumbbell set", new String[]{"adjustable", "rubber", "pair"}),
            new Item("basketball", new String[]{"size seven", "outdoor", "spalding"})
    };

    private EvalDataset() {
    }

    public static List<Group> groups() {
        Random random = new Random(20261214L);
        Instant base = Instant.parse("2026-11-01T09:00:00Z");
        User seller = new User("Eval Seller", "9000000999", "eval-seller@example.test", "hash");
        seller.setId(9001L);
        User buyer = new User("Eval Buyer", "9000000998", "eval-buyer@example.test", "hash");
        buyer.setId(9002L);

        List<Group> groups = new ArrayList<>();
        for (int i = 0; i < 50; i++) {
            Category category = switch (i % 4) {
                case 0 -> Category.ELECTRONICS;
                case 1 -> Category.BOOKS;
                case 2 -> Category.FURNITURE;
                default -> Category.SPORTS;
            };
            Item item = itemPool(category)[i % itemPool(category).length];
            Item otherItem = itemPool(category)[(i + 1) % itemPool(category).length];
            Category otherCategory = category == Category.ELECTRONICS ? Category.FURNITURE : Category.ELECTRONICS;

            int basePrice = 60 + random.nextInt(240);
            BigDecimal min = BigDecimal.valueOf(Math.max(10, basePrice - 30));
            BigDecimal max = BigDecimal.valueOf(basePrice + 40);

            BuyRequest request = request(buyer, category, item, min, max, base.plusSeconds(i * 60L));
            List<Candidate> candidates = new ArrayList<>();

            // Strong relevant listings inside the budget; every fifth group is thinner stock.
            int strong = (i % 5 == 4) ? 2 : 3;
            for (int k = 0; k < strong; k++) {
                int price = basePrice - 10 + k * 5;
                candidates.add(new Candidate(listing(seller, category, item, price, ItemCondition.GOOD,
                        richDescription(item, k), base.plusSeconds(i * 60L + 1 + k)), true));
            }
            // One relevant listing whose description barely mentions the attributes.
            candidates.add(new Candidate(listing(seller, category, item, basePrice, ItemCondition.LIKE_NEW,
                    "Good condition, barely used.", base.plusSeconds(i * 60L + 5)), true));

            // Two near misses: same category and price band, sharing two descriptive tokens so they
            // pass the keyword gate and genuinely compete for a top-3 slot.
            for (int k = 0; k < 2; k++) {
                String shared = item.attributes()[0] + ", " + item.attributes()[1];
                candidates.add(new Candidate(listing(seller, category, otherItem, basePrice - 5,
                        ItemCondition.GOOD,
                        otherItem.noun() + " in good condition. " + shared + " design, works well.",
                        base.plusSeconds(i * 60L + 6 + k)), false));
            }
            // One obvious non-candidate in another category.
            candidates.add(new Candidate(listing(seller, otherCategory, otherItem, basePrice, ItemCondition.GOOD,
                    richDescription(otherItem, 0), base.plusSeconds(i * 60L + 9)), false));

            groups.add(new Group(request, candidates));
        }
        return groups;
    }

    private static Item[] itemPool(Category category) {
        return switch (category) {
            case BOOKS -> BOOKS;
            case FURNITURE -> FURNITURE;
            case SPORTS -> SPORTS;
            default -> ELECTRONICS;
        };
    }

    private static BuyRequest request(User buyer, Category category, Item item, BigDecimal min,
                                      BigDecimal max, Instant createdAt) {
        BuyRequest request = new BuyRequest();
        request.setBuyer(buyer);
        request.setKeywords("want " + item.noun() + " " + String.join(" ", item.attributes()));
        request.setCategory(category);
        request.setMinBudget(min);
        request.setMaxBudget(max);
        request.setAcceptableCondition(ItemCondition.GOOD);
        request.setRequirements("Prefer " + item.noun() + " with " + item.attributes()[0] + ".");
        request.setStatus(RequestStatus.ACTIVE);
        request.setCreatedAt(createdAt);
        request.setUpdatedAt(createdAt);
        return request;
    }

    private static Listing listing(User seller, Category category, Item item, int price,
                                   ItemCondition condition, String description, Instant createdAt) {
        Listing listing = new Listing();
        listing.setSeller(seller);
        listing.setTitle(capitalize(item.noun()));
        listing.setCategory(category);
        listing.setDescription(description);
        listing.setCondition(condition);
        listing.setPrice(BigDecimal.valueOf(price));
        listing.setStatus(ListingStatus.AVAILABLE);
        listing.setCreatedAt(createdAt);
        listing.setUpdatedAt(createdAt);
        return listing;
    }

    private static String richDescription(Item item, int variant) {
        return capitalize(item.noun()) + " with " + String.join(", ", item.attributes())
                + ". Used for " + (variant + 1) + " semester(s), kept clean, all parts included.";
    }

    private static String capitalize(String value) {
        return Character.toUpperCase(value.charAt(0)) + value.substring(1);
    }
}
