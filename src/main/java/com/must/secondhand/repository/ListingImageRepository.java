package com.must.secondhand.repository;

import com.must.secondhand.model.entity.ListingImage;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ListingImageRepository extends JpaRepository<ListingImage, Long> {

    /** Daily upload quota: a user cannot fill the database with photos. */
    long countByUploaderIdAndCreatedAtAfter(Long uploaderId, java.time.Instant after);
}
