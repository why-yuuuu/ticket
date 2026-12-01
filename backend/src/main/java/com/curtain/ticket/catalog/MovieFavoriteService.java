package com.curtain.ticket.catalog;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.curtain.ticket.common.api.BusinessException;
import com.curtain.ticket.security.CurrentUser;
import java.util.List;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MovieFavoriteService {

    private final MovieFavoriteMapper favoriteMapper;
    private final MovieMapper movieMapper;

    public MovieFavoriteService(MovieFavoriteMapper favoriteMapper, MovieMapper movieMapper) {
        this.favoriteMapper = favoriteMapper;
        this.movieMapper = movieMapper;
    }

    @Transactional(readOnly = true)
    public List<FavoriteView> mine() {
        return favoriteMapper.selectList(
                        Wrappers.<MovieFavorite>lambdaQuery()
                                .eq(MovieFavorite::getUserId, CurrentUser.id())
                                .orderByDesc(MovieFavorite::getId))
                .stream()
                .map(favorite -> movieMapper.selectById(favorite.getMovieId()))
                .filter(movie -> movie != null)
                .map(CatalogMapper::movie)
                .map(FavoriteView::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public boolean isFavorite(long movieId) {
        return favoriteMapper.selectCount(
                Wrappers.<MovieFavorite>lambdaQuery()
                        .eq(MovieFavorite::getUserId, CurrentUser.id())
                        .eq(MovieFavorite::getMovieId, movieId)) > 0;
    }

    @Transactional
    public void add(long movieId) {
        Movie movie = movieMapper.selectById(movieId);
        if (movie == null) {
            throw BusinessException.notFound("MOVIE_NOT_FOUND", "影片不存在");
        }
        long userId = CurrentUser.id();
        if (favoriteMapper.selectCount(
                Wrappers.<MovieFavorite>lambdaQuery()
                        .eq(MovieFavorite::getUserId, userId)
                        .eq(MovieFavorite::getMovieId, movieId)) > 0) {
            return;
        }
        MovieFavorite favorite = new MovieFavorite();
        favorite.setUserId(userId);
        favorite.setMovieId(movieId);
        try {
            favoriteMapper.insert(favorite);
        } catch (DuplicateKeyException ignored) {
            // The unique key makes concurrent double-clicks idempotent.
        }
    }

    @Transactional
    public void remove(long movieId) {
        favoriteMapper.delete(
                Wrappers.<MovieFavorite>lambdaQuery()
                        .eq(MovieFavorite::getUserId, CurrentUser.id())
                        .eq(MovieFavorite::getMovieId, movieId));
    }

    public record FavoriteView(
            Long id,
            String title,
            String originalTitle,
            String posterUrl,
            String backdropUrl,
            String synopsis,
            Integer durationMinutes,
            String releaseDate,
            java.math.BigDecimal rating,
            String status,
            List<String> genres,
            String genre,
            String director,
            String castMembers) {

        private static FavoriteView from(CatalogService.MovieView movie) {
            return new FavoriteView(movie.id(), movie.title(), movie.originalTitle(),
                    movie.posterUrl(), movie.backdropUrl(), movie.synopsis(),
                    movie.durationMinutes(), movie.releaseDate(), movie.rating(),
                    movie.status(), movie.genres(), movie.genre(), movie.director(),
                    movie.castMembers());
        }
    }
}
