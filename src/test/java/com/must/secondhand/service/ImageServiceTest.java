package com.must.secondhand.service;

import com.must.secondhand.common.BizException;
import com.must.secondhand.model.entity.ListingImage;
import com.must.secondhand.repository.ListingImageRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ImageServiceTest {

    @Mock
    private ListingImageRepository imageRepository;

    private ImageService imageService;

    @BeforeEach
    void setUp() {
        imageService = new ImageService(imageRepository, 30);
    }

    private byte[] jpeg(int width, int height) throws IOException {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image, "jpg", out);
        return out.toByteArray();
    }

    @Test
    @DisplayName("Non-image uploads are refused")
    void rejectsNonImage() {
        MockMultipartFile file = new MockMultipartFile("file", "notes.txt", "text/plain", "hello".getBytes());

        assertThatThrownBy(() -> imageService.store(7L, file))
                .isInstanceOfSatisfying(BizException.class,
                        ex -> assertThat(ex.getMessage()).contains("JPEG"));
        verify(imageRepository, never()).save(any());
    }

    @Test
    @DisplayName("An empty upload is refused")
    void rejectsEmpty() {
        MockMultipartFile file = new MockMultipartFile("file", "empty.jpg", "image/jpeg", new byte[0]);

        assertThatThrownBy(() -> imageService.store(7L, file))
                .isInstanceOf(BizException.class);
    }

    @Test
    @DisplayName("A user who used the daily quota is refused with 429")
    void dailyQuotaIsEnforced() {
        when(imageRepository.countByUploaderIdAndCreatedAtAfter(any(), any())).thenReturn(30L);
        MockMultipartFile file = new MockMultipartFile("file", "desk.jpg", "image/jpeg", new byte[]{1, 2, 3});

        assertThatThrownBy(() -> imageService.store(7L, file))
                .isInstanceOfSatisfying(BizException.class, ex -> {
                    assertThat(ex.getStatus().value()).isEqualTo(429);
                    assertThat(ex.getMessage()).contains("Daily upload limit");
                });
        verify(imageRepository, never()).save(any());
    }

    @Test
    @DisplayName("A wide photo is downscaled, re-encoded to JPEG and returned as a URL")
    void downscalesAndStores() throws IOException {
        MockMultipartFile file = new MockMultipartFile("file", "desk.jpg", "image/jpeg", jpeg(1600, 1000));
        when(imageRepository.save(any(ListingImage.class))).thenAnswer(invocation -> {
            ListingImage image = invocation.getArgument(0);
            image.setId(42L);
            return image;
        });

        String url = imageService.store(7L, file);

        assertThat(url).isEqualTo("/api/images/42");
        ArgumentCaptor<ListingImage> captor = ArgumentCaptor.forClass(ListingImage.class);
        verify(imageRepository).save(captor.capture());
        ListingImage saved = captor.getValue();
        assertThat(saved.getContentType()).isEqualTo("image/jpeg");
        assertThat(saved.getUploaderId()).isEqualTo(7L);

        BufferedImage stored = ImageIO.read(new java.io.ByteArrayInputStream(saved.getData()));
        assertThat(stored.getWidth()).isEqualTo(1200);
        assertThat(stored.getHeight()).isEqualTo(750);
    }
}
