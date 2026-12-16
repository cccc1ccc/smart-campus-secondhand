package com.must.secondhand.config;

import com.must.secondhand.model.entity.Listing;
import com.must.secondhand.model.entity.ListingStatusHistory;
import com.must.secondhand.model.entity.User;
import com.must.secondhand.model.enums.Category;
import com.must.secondhand.model.enums.ItemCondition;
import com.must.secondhand.model.enums.ListingStatus;
import com.must.secondhand.repository.ListingRepository;
import com.must.secondhand.repository.ListingStatusHistoryRepository;
import com.must.secondhand.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * Seeds a small set of photo listings on an empty production database so the hosted
 * site shows real product cards instead of an empty list. Guarded by
 * {@code app.seed.photos} and by an empty listings table, so it runs at most once and
 * never touches a database that already has data.
 */
@Component
public class PhotoListingSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(PhotoListingSeeder.class);

    private static final String DEMO_STUDENT_NO = "9000000000";
    private static final String DEMO_EMAIL = "demo-seller@campus-loop.local";
    private static final String DEMO_NAME = "Campus Loop Demo";
    private static final String DEMO_PASSWORD = "DemoOnly123!";

    private final UserRepository userRepository;
    private final ListingRepository listingRepository;
    private final ListingStatusHistoryRepository statusHistoryRepository;
    private final PasswordEncoder passwordEncoder;

    @Value("${app.seed.photos:false}")
    private boolean photoSeedEnabled;

    public PhotoListingSeeder(UserRepository userRepository,
                              ListingRepository listingRepository,
                              ListingStatusHistoryRepository statusHistoryRepository,
                              PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.listingRepository = listingRepository;
        this.statusHistoryRepository = statusHistoryRepository;
        this.passwordEncoder = passwordEncoder;
    }

    private record Seed(String title, Category category, ItemCondition condition, String price,
                        String description, String photoUrl) {
    }

    private static final List<Seed> SEEDS = List.of(
            new Seed("MacBook Air 13-inch 2019 (i5 / 8GB / 256GB)", Category.ELECTRONICS,
                    ItemCondition.GOOD, "3200.00",
                    "Space grey MacBook Air bought in 2020 for coursework. Battery cycle count 312, still lasts about 6 hours of light use. Two small scuffs on the bottom shell, screen has no scratches or dead pixels. Comes with the original 30W charger and a clear hard case. Reset to factory macOS before handover. Reason for selling: upgraded to a 14-inch Pro.",
                    "/img/listing-0.jpg"),
            new Seed("Dell 24-inch IPS Monitor 75Hz + Desk Setup Bundle", Category.ELECTRONICS,
                    ItemCondition.LIKE_NEW, "780.00",
                    "24-inch 1080p IPS panel, 75Hz, HDMI and VGA inputs. Bought new last semester, used only on a desk with a screen protector. No dead pixels, no backlight bleed worth mentioning. Bundle includes the HDMI cable, a monitor stand riser, and a small cable organiser. Ideal for a dorm study desk.",
                    "/img/listing-60.jpg"),
            new Seed("MacBook Pro 13-inch 2020 (i5 / 16GB / 512GB) + Accessories", Category.ELECTRONICS,
                    ItemCondition.GOOD, "4500.00",
                    "MacBook Pro 13-inch with Touch Bar, 16GB RAM and 512GB SSD. Used for two semesters of programming courses, keyboard and trackpad work perfectly. Includes a 61W USB-C charger, a USB-C to HDMI adapter, and a felt sleeve. A few light marks on the lid, no dents. Happy to demo before you buy.",
                    "/img/listing-180.jpg"),
            new Seed("MacBook Air M1 2020 (8GB / 256GB) with Wireless Mouse", Category.ELECTRONICS,
                    ItemCondition.LIKE_NEW, "3800.00",
                    "Apple M1 MacBook Air in gold, 8GB unified memory and 256GB SSD. Silent fanless design, battery health 89%. Screen and body are clean, only minor wear on the charger. Comes with a Logitech wireless mouse and a USB-C hub. Great for note-taking, coding and light editing.",
                    "/img/listing-201.jpg"),
            new Seed("Canon Vintage 35mm Film Camera (working)", Category.OTHER,
                    ItemCondition.FAIR, "650.00",
                    "Classic rangefinder-style 35mm film camera, fully mechanical and still working. Shutter fires at all speeds, light seals replaced last year, lens is clear with no fungus. Body shows honest age-related wear, which suits its vintage look. Sold as a collector / hobby item, film not included. A fun piece for anyone into analogue photography.",
                    "/img/listing-250.jpg"),
            new Seed("Logitech Mechanical Keyboard + Wireless Mouse Combo", Category.ELECTRONICS,
                    ItemCondition.LIKE_NEW, "320.00",
                    "Full-size mechanical keyboard with brown switches and a matching wireless mouse. Used for one semester, all keys register correctly, no sticky keys. Keycaps cleaned, mouse scroll wheel and buttons are smooth. Includes USB-C charging cable for the keyboard and a USB receiver for the mouse. Quiet enough for shared dorm use.",
                    "/img/listing-366.jpg")
    );

    @Override
    public void run(ApplicationArguments args) {
        if (!photoSeedEnabled) {
            return;
        }
        if (listingRepository.count() > 0) {
            log.info("Photo seed skipped: listings already exist");
            return;
        }

        User seller = userRepository.findByStudentNo(DEMO_STUDENT_NO).orElseGet(() -> {
            User user = new User(DEMO_NAME, DEMO_STUDENT_NO, DEMO_EMAIL,
                    passwordEncoder.encode(DEMO_PASSWORD));
            user.setCreatedAt(Instant.now());
            user.setContact("WeChat: campusloop_demo · Telegram: @campusloop_demo");
            return userRepository.save(user);
        });

        for (Seed seed : SEEDS) {
            Listing listing = new Listing();
            listing.setSeller(seller);
            listing.setTitle(seed.title());
            listing.setCategory(seed.category());
            listing.setDescription(seed.description());
            listing.setCondition(seed.condition());
            listing.setPrice(new BigDecimal(seed.price()));
            listing.setStatus(ListingStatus.AVAILABLE);
            listing.setPhotoUrl(seed.photoUrl());
            Instant now = Instant.now();
            listing.setCreatedAt(now);
            listing.setUpdatedAt(now);
            listing = listingRepository.save(listing);
            statusHistoryRepository.save(new ListingStatusHistory(
                    listing, null, ListingStatus.AVAILABLE, seller.getId()));
        }
        log.info("Photo seed inserted {} listings for seller {}", SEEDS.size(), seller.getId());
    }
}
