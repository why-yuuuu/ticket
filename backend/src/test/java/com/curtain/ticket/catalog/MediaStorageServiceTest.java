package com.curtain.ticket.catalog;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.curtain.ticket.common.api.BusinessException;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;

class MediaStorageServiceTest {

    @TempDir
    Path tempDir;

    @Test
    void storesJpegAndReturnsPublicUrl() throws Exception {
        MediaStorageService service = new MediaStorageService(tempDir.toString());
        MockMultipartFile file = new MockMultipartFile(
                "file", "poster.jpg", "image/jpeg", jpeg());

        String url = service.storeMovieImage(file);

        assertThat(url).startsWith("/media/movies/").endsWith(".jpg");
        assertThat(Files.exists(tempDir.resolve("movies")
                .resolve(url.substring("/media/movies/".length())))).isTrue();
    }

    @Test
    void rejectsFileWhoseContentDoesNotMatchImageType() {
        MediaStorageService service = new MediaStorageService(tempDir.toString());
        MockMultipartFile file = new MockMultipartFile(
                "file", "poster.jpg", "image/jpeg", "not-an-image".getBytes());

        assertThatThrownBy(() -> service.storeMovieImage(file))
                .isInstanceOfSatisfying(BusinessException.class,
                        error -> assertThat(error.code()).isEqualTo("IMAGE_TYPE_INVALID"));
        assertThat(Files.exists(tempDir.resolve("movies"))).isFalse();
    }

    @Test
    void rejectsTruncatedPngEvenWhenItsHeaderLooksValid() {
        MediaStorageService service = new MediaStorageService(tempDir.toString());
        MockMultipartFile file = new MockMultipartFile(
                "file", "poster.png", "image/png",
                new byte[]{(byte) 0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a, 0x01});

        assertThatThrownBy(() -> service.storeMovieImage(file))
                .isInstanceOfSatisfying(BusinessException.class,
                        error -> assertThat(error.code()).isEqualTo("IMAGE_TYPE_INVALID"));
    }

    @Test
    void rejectsOversizedImageBeforeReadingIt() {
        MediaStorageService service = new MediaStorageService(tempDir.toString());
        MockMultipartFile file = new MockMultipartFile(
                "file", "poster.png", "image/png", new byte[8 * 1024 * 1024 + 1]);

        assertThatThrownBy(() -> service.storeMovieImage(file))
                .isInstanceOfSatisfying(BusinessException.class,
                        error -> assertThat(error.code()).isEqualTo("IMAGE_TOO_LARGE"));
    }

    private byte[] jpeg() throws Exception {
        BufferedImage image = new BufferedImage(2, 2, BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        ImageIO.write(image, "jpg", output);
        return output.toByteArray();
    }
}
