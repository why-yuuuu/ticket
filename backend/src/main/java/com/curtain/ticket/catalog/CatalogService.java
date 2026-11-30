package com.curtain.ticket.catalog;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.curtain.ticket.common.api.BusinessException;
import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CatalogService {

    private final MovieMapper movieMapper;
    private final CinemaMapper cinemaMapper;

    public CatalogService(MovieMapper movieMapper, CinemaMapper cinemaMapper) {
        this.movieMapper = movieMapper;
        this.cinemaMapper = cinemaMapper;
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
            String status) {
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

