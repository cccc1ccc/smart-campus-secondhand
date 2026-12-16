package com.must.secondhand.repository;

import com.must.secondhand.model.entity.Listing;
import com.must.secondhand.model.entity.User;
import com.must.secondhand.model.enums.Category;
import com.must.secondhand.model.enums.ItemCondition;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;

import java.math.BigDecimal;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
class ListingVersionTest {

    @Autowired
    private TestEntityManager entityManager;

    @Test
    @DisplayName("Updating a listing bumps its optimistic-lock version")
    void updateIncrementsVersion() {
        User seller = new User("Seller", "9000000001", "seller@example.test", "hash");
        seller.setCreatedAt(Instant.now());
        entityManager.persist(seller);

        Listing listing = new Listing();
        listing.setSeller(seller);
        listing.setTitle("Desk lamp");
        listing.setCategory(Category.OTHER);
        listing.setCondition(ItemCondition.GOOD);
        listing.setDescription("Working lamp with a warm bulb.");
        listing.setPrice(new BigDecimal("45.00"));
        entityManager.persist(listing);
        entityManager.flush();

        assertThat(listing.getVersion()).isZero();

        listing.setTitle("Desk lamp (warm bulb included)");
        entityManager.flush();

        assertThat(listing.getVersion()).isEqualTo(1L);
    }
}
