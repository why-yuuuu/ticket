package com.curtain.ticket.catalog;

import com.curtain.ticket.common.api.BusinessException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import javax.imageio.ImageIO;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

@Service
public class MediaStorageService {

    private static final long MAX_BYTES = 8L * 1024 * 1024;
    private static final Set<String> ALLOWED_TYPES = Set.of("image/jpeg", "image/png", "image/webp");

    private final Path mediaRoot;

    public MediaStorageService(@Value("${app.media.root:../media}") String mediaRoot) {
        this.mediaRoot = Path.of(mediaRoot).toAbsolutePath().normalize().resolve("movies");
    }

    public String storeMovieImage(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw BusinessException.badRequest("IMAGE_REQUIRED", "请选择要上传的图片");
        }
        if (file.getSize() > MAX_BYTES) {
            throw BusinessException.badRequest("IMAGE_TOO_LARGE", "图片不能超过 8 MB");
        }
        String extension = extensionOf(file);
        String contentType = file.getContentType() == null
                ? "" : file.getContentType().toLowerCase(Locale.ROOT);
        if (!ALLOWED_TYPES.contains(contentType) || !isDecodableImage(file, extension)) {
            throw BusinessException.badRequest("IMAGE_TYPE_INVALID", "仅支持 JPG、PNG 或 WebP 图片");
        }
        try {
            Files.createDirectories(mediaRoot);
            String filename = UUID.randomUUID().toString().replace("-", "") + "." + extension;
            Path target = mediaRoot.resolve(filename).normalize();
            if (!target.startsWith(mediaRoot)) {
                throw BusinessException.badRequest("IMAGE_PATH_INVALID", "图片路径不正确");
            }
            try (InputStream input = file.getInputStream()) {
                Files.copy(input, target, StandardCopyOption.REPLACE_EXISTING);
            }
            return "/media/movies/" + filename;
        } catch (IOException error) {
            throw new IllegalStateException("Unable to save uploaded image", error);
        }
    }

    private String extensionOf(MultipartFile file) {
        String name = file.getOriginalFilename();
        if (name == null) return null;
        int dot = name.lastIndexOf('.');
        if (dot < 0) return null;
        String extension = name.substring(dot + 1).toLowerCase(Locale.ROOT);
        return Set.of("jpg", "jpeg", "png", "webp").contains(extension)
                ? ("jpeg".equals(extension) ? "jpg" : extension) : null;
    }

    private boolean isDecodableImage(MultipartFile file, String extension) {
        if (extension == null) return false;
        try (InputStream input = file.getInputStream()) {
            String format = ImageIO.read(input) == null ? null : extension;
            if (format == null) return false;
        } catch (IOException error) {
            return false;
        }
        try (InputStream input = file.getInputStream()) {
            byte[] header = input.readNBytes(12);
            if ("jpg".equals(extension)) {
                return header.length >= 3
                        && (header[0] & 0xff) == 0xff
                        && (header[1] & 0xff) == 0xd8
                        && (header[2] & 0xff) == 0xff;
            }
            if ("png".equals(extension)) {
                return header.length >= 8
                        && (header[0] & 0xff) == 0x89
                        && header[1] == 0x50 && header[2] == 0x4e && header[3] == 0x47;
            }
            return header.length >= 12
                    && header[0] == 'R' && header[1] == 'I' && header[2] == 'F' && header[3] == 'F'
                    && header[8] == 'W' && header[9] == 'E' && header[10] == 'B' && header[11] == 'P';
        } catch (IOException error) {
            return false;
        }
    }
}
