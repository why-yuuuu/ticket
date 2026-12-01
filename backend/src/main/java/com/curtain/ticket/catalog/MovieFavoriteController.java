package com.curtain.ticket.catalog;

import java.util.List;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class MovieFavoriteController {

    private final MovieFavoriteService favoriteService;

    public MovieFavoriteController(MovieFavoriteService favoriteService) {
        this.favoriteService = favoriteService;
    }

    @GetMapping("/me/favorites")
    public List<MovieFavoriteService.FavoriteView> mine() {
        return favoriteService.mine();
    }

    @GetMapping("/movies/{movieId}/favorite")
    public FavoriteState state(@PathVariable long movieId) {
        return new FavoriteState(favoriteService.isFavorite(movieId));
    }

    @PostMapping("/movies/{movieId}/favorite")
    public FavoriteState add(@PathVariable long movieId) {
        favoriteService.add(movieId);
        return new FavoriteState(true);
    }

    @DeleteMapping("/movies/{movieId}/favorite")
    public FavoriteState remove(@PathVariable long movieId) {
        favoriteService.remove(movieId);
        return new FavoriteState(false);
    }

    public record FavoriteState(boolean favorite) {
    }
}
