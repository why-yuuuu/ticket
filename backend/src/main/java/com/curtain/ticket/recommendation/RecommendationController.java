package com.curtain.ticket.recommendation;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/recommendations")
public class RecommendationController {

    private final RecommendationEngine recommendationEngine;

    public RecommendationController(RecommendationEngine recommendationEngine) {
        this.recommendationEngine = recommendationEngine;
    }

    @PostMapping
    public RecommendationResponse recommend(@Valid @RequestBody RecommendationRequest request) {
        RecommendationEngine.RecommendationResult result = recommendationEngine.recommend(
                new RecommendationEngine.RecommendationQuery(
                        request.preferredGenre(), request.limit(), null));
        return new RecommendationResponse(
                result.algorithmVersion(), result.reason(), result.movies());
    }

    public record RecommendationRequest(
            String preferredGenre,
            @Min(1) @Max(20) int limit) {
    }

    public record RecommendationResponse(
            String algorithmVersion,
            String reason,
            java.util.List<com.curtain.ticket.catalog.CatalogService.MovieView> movies) {
    }
}

