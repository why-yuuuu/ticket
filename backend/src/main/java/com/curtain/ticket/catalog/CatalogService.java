package com.curtain.ticket.catalog;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.curtain.ticket.admin.CinemaAdminMapper;
import com.curtain.ticket.common.api.BusinessException;
import com.curtain.ticket.security.CurrentUser;
import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CatalogService {

    private final MovieMapper movieMapper;
    private final CinemaMapper cinemaMapper;
    private final CinemaAdminMapper cinemaAdminMapper;

    public CatalogService(
            MovieMapper movieMapper,
            CinemaMapper cinemaMapper,
            CinemaAdminMapper cinemaAdminMapper) {
        this.movieMapper = movieMapper;
        this.cinemaMapper = cinemaMapper;
        this.cinemaAdminMapper = cinemaAdminMapper;
    }

    @Transactional(readOnly = true)
    public List<MovieView> movies(String status) {
        var query = Wrappers.<Movie>lambdaQuery()
                .eq(status != null && !status.isBlank(), Movie::getStatus, status)
                .orderByDesc(Movie::getRating)
                .orderByAsc(Movie::getTitle);
        return movieMapper.selectList(query).stream().map(CatalogMapper::movie).toList();
    }

    @Transactional(readOnly = true)
    public MovieView movie(long id) {
        Movie movie = movieMapper.selectById(id);
        if (movie == null) {
            throw BusinessException.notFound("MOVIE_NOT_FOUND", "影片不存在");
        }
        return CatalogMapper.movie(movie);
    }

    @Transactional(readOnly = true)
    public List<CinemaView> cinemas(
            String cityCode, BigDecimal latitude, BigDecimal longitude) {
        List<Cinema> cinemas = cinemaMapper.selectList(
                Wrappers.<Cinema>lambdaQuery()
                        .eq(cityCode != null && !cityCode.isBlank(), Cinema::getCityCode, cityCode)
                        .eq(Cinema::getStatus, "ACTIVE")
                        .orderByAsc(Cinema::getId));

        return cinemas.stream()
                .map(cinema -> new CinemaView(
                        cinema.id(),
                        cinema.name(),
                        cinema.address(),
                        cinema.cityCode(),
                        cinema.longitude(),
                        cinema.latitude(),
                        cinema.phone(),
                        distanceKm(latitude, longitude, cinema.latitude(), cinema.longitude())))
                .sorted(Comparator.comparing(
                        CinemaView::distanceKm,
                        Comparator.nullsLast(Comparator.naturalOrder())))
                .toList();
    }

    @Transactional(readOnly = true)
    public CinemaView cinema(long id) {
        Cinema cinema = cinemaMapper.selectById(id);
        if (cinema == null || !"ACTIVE".equals(cinema.status())) {
            throw BusinessException.notFound("CINEMA_NOT_FOUND", "影院不存在");
        }
        return new CinemaView(cinema.id(), cinema.name(), cinema.address(), cinema.cityCode(),
                cinema.longitude(), cinema.latitude(), cinema.phone(), null);
    }

    @Transactional
    public MovieView createMovie(CatalogController.AdminMovieRequest request) {
        assertOperatorHasCinema();
        String title = request.title().trim();
        if (movieMapper.selectCount(
                Wrappers.<Movie>lambdaQuery().eq(Movie::getTitle, title)) > 0) {
            throw BusinessException.conflict("MOVIE_TITLE_EXISTS", "已存在同名影片");
        }
        Movie movie = fromRequest(request);
        movie.setStatus("SHOWING");
        movieMapper.insert(movie);
        return CatalogMapper.movie(movie);
    }

    @Transactional
    public MovieView updateMovie(long id, CatalogController.AdminMovieRequest request) {
        assertOperatorHasCinema();
        Movie existing = movieMapper.selectById(id);
        if (existing == null) {
            throw BusinessException.notFound("MOVIE_NOT_FOUND", "影片不存在");
        }
        String title = request.title().trim();
        if (movieMapper.selectCount(
                Wrappers.<Movie>lambdaQuery()
                        .eq(Movie::getTitle, title)
                        .ne(Movie::getId, id)) > 0) {
            throw BusinessException.conflict("MOVIE_TITLE_EXISTS", "已存在同名影片");
        }
        Movie updated = fromRequest(request);
        updated.setId(id);
        updated.setStatus(existing.status());
        updated.setRating(existing.rating());
        movieMapper.updateById(updated);
        return CatalogMapper.movie(movieMapper.selectById(id));
    }

    @Transactional
    public MovieView updateMovieStatus(long id, String status) {
        assertOperatorHasCinema();
        Movie movie = movieMapper.selectById(id);
        if (movie == null) {
            throw BusinessException.notFound("MOVIE_NOT_FOUND", "影片不存在");
        }
        if (!List.of("SHOWING", "OFFLINE", "UPCOMING").contains(status)) {
            throw BusinessException.badRequest("MOVIE_STATUS_INVALID", "影片状态不正确");
        }
        movie.setStatus(status);
        movieMapper.updateById(movie);
        return CatalogMapper.movie(movie);
    }

    private void assertOperatorHasCinema() {
        Integer mappingCount = cinemaAdminMapper.countForUser(CurrentUser.id());
        if (mappingCount == null || mappingCount == 0) {
            throw BusinessException.forbidden(
                    "CINEMA_SCOPE_DENIED", "运营账号尚未绑定影院，无权维护影片目录");
        }
    }

    private Movie fromRequest(CatalogController.AdminMovieRequest request) {
        Movie movie = new Movie();
        movie.setTitle(request.title().trim());
        movie.setOriginalTitle(request.originalTitle().trim());
        movie.setGenre(blankToNull(request.genre()));
        movie.setDirector(blankToNull(request.director()));
        movie.setCastMembers(blankToNull(request.cast()));
        movie.setPosterUrl(blankToNull(request.posterUrl()));
        movie.setBackdropUrl(blankToNull(request.backdropUrl()));
        movie.setSynopsis(request.synopsis().trim());
        movie.setDurationMinutes(request.durationMinutes());
        movie.setReleaseDate(request.releaseDate() == null || request.releaseDate().isBlank()
                ? null : java.time.LocalDate.parse(request.releaseDate()));
        return movie;
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private Double distanceKm(BigDecimal lat1, BigDecimal lng1, BigDecimal lat2, BigDecimal lng2) {
        if (lat1 == null || lng1 == null || lat2 == null || lng2 == null) {
            return null;
        }
        double earthRadius = 6371.0;
        double dLat = Math.toRadians(lat2.doubleValue() - lat1.doubleValue());
        double dLng = Math.toRadians(lng2.doubleValue() - lng1.doubleValue());
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1.doubleValue()))
                * Math.cos(Math.toRadians(lat2.doubleValue()))
                * Math.sin(dLng / 2) * Math.sin(dLng / 2);
        return Math.round(earthRadius * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a)) * 10.0) / 10.0;
    }

    public record MovieView(
            Long id,
            String title,
            String originalTitle,
            String posterUrl,
            String backdropUrl,
            String synopsis,
            Integer durationMinutes,
            String releaseDate,
            BigDecimal rating,
            String status,
            List<String> genres,
            String genre,
            String director,
            String castMembers) {
    }

    public record CinemaView(
            Long id,
            String name,
            String address,
            String cityCode,
            BigDecimal longitude,
            BigDecimal latitude,
            String phone,
            Double distanceKm) {
    }
}

