package com.curtain.ticket.catalog;

import java.math.BigDecimal;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

@RestController
@RequestMapping("/api/v1")
public class CatalogController {

    private final CatalogService catalogService;

    public CatalogController(CatalogService catalogService) {
        this.catalogService = catalogService;
    }

    @GetMapping("/movies")
    public List<CatalogService.MovieView> movies(
            @RequestParam(required = false) String status) {
        return catalogService.movies(status);
    }

    @GetMapping("/movies/{id}")
    public CatalogService.MovieView movie(@PathVariable long id) {
        return catalogService.movie(id);
    }

    @GetMapping("/cinemas")
    public List<CatalogService.CinemaView> cinemas(
            @RequestParam(required = false) String cityCode,
            @RequestParam(required = false) BigDecimal latitude,
            @RequestParam(required = false) BigDecimal longitude) {
        return catalogService.cinemas(cityCode, latitude, longitude);
    }

    @GetMapping("/cinemas/{id}")
    public CatalogService.CinemaView cinema(@PathVariable long id) {
        return catalogService.cinema(id);
    }

    @PostMapping("/admin/movies")
    @org.springframework.security.access.prepost.PreAuthorize("hasRole('CINEMA_ADMIN')")
    public CatalogService.MovieView createMovie(
            @Valid @RequestBody AdminMovieRequest request) {
        return catalogService.createMovie(request);
    }

    @PutMapping("/admin/movies/{id}")
    @org.springframework.security.access.prepost.PreAuthorize("hasRole('CINEMA_ADMIN')")
    public CatalogService.MovieView updateMovie(
            @PathVariable long id, @Valid @RequestBody AdminMovieRequest request) {
        return catalogService.updateMovie(id, request);
    }

    @PostMapping("/admin/movies/{id}/status")
    @org.springframework.security.access.prepost.PreAuthorize("hasRole('CINEMA_ADMIN')")
    public CatalogService.MovieView updateMovieStatus(
            @PathVariable long id, @Valid @RequestBody MovieStatusRequest request) {
        return catalogService.updateMovieStatus(id, request.status());
    }

    public record AdminMovieRequest(
            @NotBlank(message = "请填写影片名称")
            @Size(max = 120, message = "影片名称最多 120 个字符")
            String title,
            @NotBlank(message = "请填写外文片名")
            @Size(max = 160, message = "外文片名最多 160 个字符")
            String originalTitle,
            @Size(max = 500, message = "海报地址过长")
            String posterUrl,
            @Size(max = 500, message = "背景图地址过长")
            String backdropUrl,
            @NotBlank(message = "请填写影片简介")
            @Size(max = 2000, message = "影片简介最多 2000 个字符")
            String synopsis,
            @Min(value = 1, message = "影片时长必须大于 0")
            @Max(value = 500, message = "影片时长不能超过 500 分钟")
            int durationMinutes,
            @Pattern(regexp = "^$|^\\d{4}-\\d{2}-\\d{2}$", message = "上映日期格式不正确")
            String releaseDate,
            String genre,
            String director,
            String cast) {
    }

    public record MovieStatusRequest(
            @Pattern(regexp = "SHOWING|OFFLINE|UPCOMING", message = "影片状态不正确")
            String status) {
    }
}

