package com.curtain.ticket.review;

import com.curtain.ticket.security.CurrentUser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class ReviewController {

    private final ReviewService reviewService;

    public ReviewController(ReviewService reviewService) {
        this.reviewService = reviewService;
    }

    @GetMapping("/reviews")
    public ReviewService.ReviewPage list(
            @RequestParam(required = false) Long movieId,
            @RequestParam(required = false) Long cinemaId,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return reviewService.list(movieId, cinemaId, page, size);
    }

    @GetMapping("/me/reviews")
    public List<ReviewService.ReviewView> mine() {
        return reviewService.mine(CurrentUser.id());
    }

    @GetMapping("/me/reviewable-tickets")
    public List<ReviewService.TicketView> reviewable() {
        return reviewService.reviewableTickets(CurrentUser.id());
    }

    @PostMapping("/reviews")
    public ReviewService.ReviewView create(@Valid @RequestBody CreateReviewRequest request) {
        return reviewService.create(CurrentUser.id(), request.ticketNo(),
                request.rating(), request.content());
    }

    public record CreateReviewRequest(
            @NotBlank(message = "票号不能为空") String ticketNo,
            int rating,
            @NotBlank(message = "请写一点观后感")
            String content) {
    }
}
