package com.must.secondhand.model.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;

import java.time.Instant;

/**
 * An uploaded product photo. Bytes live in the database so the picture survives container
 * redeploys on hosts with an ephemeral filesystem; it is served from {@code /api/images/{id}}.
 */
@Entity
@Table(name = "listing_images")
public class ListingImage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "content_type", nullable = false, length = 60)
    private String contentType;

    // LONGBLOB explicitly: Hibernate 6 maps @Lob byte[] to tinyblob on MySQL (255 bytes),
    // which rejected every real photo on the hosted database.
    @Lob
    @Column(nullable = false, columnDefinition = "LONGBLOB")
    private byte[] data;

    @Column(name = "uploader_id")
    private Long uploaderId;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    public ListingImage() {
    }

    public ListingImage(String contentType, byte[] data, Long uploaderId) {
        this.contentType = contentType;
        this.data = data;
        this.uploaderId = uploaderId;
    }

    public Long getId() {
        return id;
    }

    /** Used by tests to stand in for the generated identity. */
    public void setId(Long id) {
        this.id = id;
    }

    public String getContentType() {
        return contentType;
    }

    public byte[] getData() {
        return data;
    }

    public Long getUploaderId() {
        return uploaderId;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
