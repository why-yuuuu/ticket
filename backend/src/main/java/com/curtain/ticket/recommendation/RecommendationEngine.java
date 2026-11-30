package com.curtain.ticket.recommendation;

import com.curtain.ticket.catalog.CatalogService;
import java.util.List;

/**
 * Stable, read-only recommendation boundary.
 *
 * <p>An AI implementation can replace the rule-based bean later without changing the HTTP
 * contract. Implementations must never write seats, orders, payments, or tickets.
 */
public interface RecommendationEngine {

    RecommendationResult recommend(RecommendationQuery query);

    record RecommendationQuery(String preferredGenre, int limit, Long userId) {
    }

    record RecommendationResult(
            String algorithmVersion,
            String reason,
            List<CatalogService.MovieView> movies) {
    }
}
