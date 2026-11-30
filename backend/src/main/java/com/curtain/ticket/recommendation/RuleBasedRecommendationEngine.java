package com.curtain.ticket.recommendation;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.curtain.ticket.catalog.CatalogMapper;
import com.curtain.ticket.catalog.CatalogService;
import com.curtain.ticket.catalog.Movie;
import com.curtain.ticket.catalog.MovieMapper;
import java.util.Comparator;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class RuleBasedRecommendationEngine implements RecommendationEngine {

    private final MovieMapper movieMapper;

    public RuleBasedRecommendationEngine(MovieMapper movieMapper) {
        this.movieMapper = movieMapper;
    }

    @Override
    public RecommendationResult recommend(RecommendationQuery query) {
        String genre = query.preferredGenre() == null
                ? null
                : query.preferredGenre().trim().toLowerCase();
        // The demo catalogue has no genre column. Matching catalogue text keeps the
        // contract useful without adding a schema migration only for rule ranking.
        Comparator<CatalogService.MovieView> ranking = Comparator
                .comparing((CatalogService.MovieView movie) -> matches(movie, genre))
                .reversed()
                .thenComparing(CatalogService.MovieView::rating,
                        Comparator.nullsLast(Comparator.reverseOrder()))
                .thenComparing(CatalogService.MovieView::id);

        List<CatalogService.MovieView> movies = movieMapper.selectList(
                        Wrappers.<Movie>lambdaQuery().eq(Movie::getStatus, "SHOWING"))
                .stream()
                .map(CatalogMapper::movie)
                .sorted(ranking)
                .limit(query.limit())
                .toList();
        String reason = genre == null || genre.isBlank()
                ? "结合当前热映影片口碑排序"
                : "优先匹配你偏好的" + query.preferredGenre() + "题材，再按口碑排序";
        return new RecommendationResult("rules-v1", reason, movies);
    }

    private boolean matches(CatalogService.MovieView movie, String genre) {
        if (genre == null || genre.isBlank()) {
            return true;
        }
        String text = (movie.title() + " " + movie.originalTitle() + " " + movie.synopsis())
                .toLowerCase();
        return text.contains(genre);
    }
}
