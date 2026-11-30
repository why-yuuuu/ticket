package com.curtain.ticket.catalog;

import java.math.BigDecimal;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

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
}

