package com.curtain.ticket.catalog;

import java.math.BigDecimal;

public final class CatalogMapper {

    private CatalogMapper() {
    }

    public static CatalogService.MovieView movie(Movie movie) {
        return new CatalogService.MovieView(movie.id(), movie.title(), movie.originalTitle(),
                movie.posterUrl(), movie.backdropUrl(), movie.synopsis(), movie.durationMinutes(),
                movie.releaseDate() == null ? null : movie.releaseDate().toString(),
                movie.rating(), movie.status(), movie.genres(),
                movie.genre(), movie.director(), movie.castMembers());
    }
}
