package com.curtain.ticket.catalog;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1")
public class MediaController {

    private final MediaStorageService mediaStorageService;

    public MediaController(MediaStorageService mediaStorageService) {
        this.mediaStorageService = mediaStorageService;
    }

    @PostMapping("/admin/media/movies")
    @PreAuthorize("hasRole('CINEMA_ADMIN')")
    public UploadResult uploadMovieImage(@RequestPart("file") MultipartFile file) {
        return new UploadResult(mediaStorageService.storeMovieImage(file));
    }

    public record UploadResult(String url) {
    }
}
