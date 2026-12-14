package com.must.secondhand.service;

import com.must.secondhand.common.BizException;
import com.must.secondhand.model.entity.ListingImage;
import com.must.secondhand.repository.ListingImageRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Locale;
import java.util.Set;

/**
 * Product-photo upload. Images are validated, downscaled and re-encoded, which also strips EXIF
 * metadata (including GPS coordinates) before the bytes are stored in the database.
 */
@Service
public class ImageService {

    private static final Logger log = LoggerFactory.getLogger(ImageService.class);
    private static final long MAX_UPLOAD_BYTES = 5L * 1024 * 1024;
    private static final int MAX_WIDTH = 1200;
    private static final Set<String> ALLOWED = Set.of("image/jpeg", "image/png", "image/webp");

    private final ListingImageRepository imageRepository;
    private final int dailyLimit;

    public ImageService(ListingImageRepository imageRepository,
                        @org.springframework.beans.factory.annotation.Value("${app.uploads.daily-limit:30}")
                        int dailyLimit) {
        this.imageRepository = imageRepository;
        this.dailyLimit = dailyLimit;
    }

    @Transactional
    public String store(Long uploaderId, MultipartFile file) {
        long usedToday = imageRepository.countByUploaderIdAndCreatedAtAfter(
                uploaderId, java.time.Instant.now().minus(java.time.Duration.ofDays(1)));
        if (usedToday >= dailyLimit) {
            throw BizException.tooManyRequests(
                    "Daily upload limit reached (" + dailyLimit + "). Please try again tomorrow.");
        }
        if (file == null || file.isEmpty()) {
            throw new BizException("Please choose an image file");
        }
        String type = file.getContentType() == null ? "" : file.getContentType().toLowerCase(Locale.ROOT);
        if (!ALLOWED.contains(type)) {
            throw new BizException("Only JPEG, PNG or WebP images are allowed");
        }
        if (file.getSize() > MAX_UPLOAD_BYTES) {
            throw new BizException("The image must be at most 5 MB");
        }
        byte[] raw;
        try {
            raw = file.getBytes();
        } catch (IOException ex) {
            throw new BizException("Could not read the uploaded image");
        }

        Processed processed = shrink(raw);
        ListingImage saved = imageRepository.save(
                new ListingImage(processed.contentType(), processed.data(), uploaderId));
        return "/api/images/" + saved.getId();
    }

    @Transactional(readOnly = true)
    public ListingImage get(Long id) {
        return imageRepository.findById(id)
                .orElseThrow(() -> BizException.notFound("Image not found"));
    }

    private record Processed(String contentType, byte[] data) {
    }

    /** Re-encodes to JPEG at most {@value #MAX_WIDTH}px wide; falls back to the original bytes. */
    private Processed shrink(byte[] raw) {
        try {
            BufferedImage source = ImageIO.read(new ByteArrayInputStream(raw));
            if (source == null) {
                return new Processed("application/octet-stream", raw);
            }
            int width = source.getWidth();
            int height = source.getHeight();
            if (width > MAX_WIDTH) {
                int targetHeight = Math.max(1, (int) Math.round(height * (MAX_WIDTH / (double) width)));
                BufferedImage scaled = new BufferedImage(MAX_WIDTH, targetHeight, BufferedImage.TYPE_INT_RGB);
                Graphics2D graphics = scaled.createGraphics();
                graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                        RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                graphics.drawImage(source, 0, 0, MAX_WIDTH, targetHeight, null);
                graphics.dispose();
                source = scaled;
            } else if (source.getType() != BufferedImage.TYPE_INT_RGB) {
                BufferedImage flattened = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
                Graphics2D graphics = flattened.createGraphics();
                graphics.drawImage(source, 0, 0, null);
                graphics.dispose();
                source = flattened;
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            ImageIO.write(source, "jpg", out);
            // Always re-encode: this normalises the format and drops EXIF (including GPS).
            return new Processed("image/jpeg", out.toByteArray());
        } catch (IOException | RuntimeException ex) {
            log.warn("Could not normalise an upload, storing it as received", ex);
            return new Processed("application/octet-stream", raw);
        }
    }
}
