package com.curtain.ticket.review;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.curtain.ticket.catalog.Cinema;
import com.curtain.ticket.catalog.CinemaMapper;
import com.curtain.ticket.catalog.Movie;
import com.curtain.ticket.catalog.MovieMapper;
import com.curtain.ticket.common.api.BusinessException;
import com.curtain.ticket.scheduling.Screening;
import com.curtain.ticket.scheduling.ScreeningMapper;
import com.curtain.ticket.ticketing.Ticket;
import com.curtain.ticket.ticketing.TicketMapper;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReviewService {

    private final MovieReviewMapper reviewMapper;
    private final TicketMapper ticketMapper;
    private final ScreeningMapper screeningMapper;
    private final MovieMapper movieMapper;
    private final CinemaMapper cinemaMapper;

    public ReviewService(
            MovieReviewMapper reviewMapper,
            TicketMapper ticketMapper,
            ScreeningMapper screeningMapper,
            MovieMapper movieMapper,
            CinemaMapper cinemaMapper) {
        this.reviewMapper = reviewMapper;
        this.ticketMapper = ticketMapper;
        this.screeningMapper = screeningMapper;
        this.movieMapper = movieMapper;
        this.cinemaMapper = cinemaMapper;
    }

    @Transactional(readOnly = true)
    public List<TicketView> reviewableTickets(long userId) {
        return ticketMapper.selectList(
                        Wrappers.<Ticket>lambdaQuery()
                                .eq(Ticket::getUserId, userId)
                                .eq(Ticket::getStatus, "USED")
                                .orderByDesc(Ticket::getUsedAt))
                .stream()
                .filter(ticket -> reviewMapper.selectCount(
                        Wrappers.<MovieReview>lambdaQuery().eq(MovieReview::getTicketId, ticket.id())) == 0)
                .map(this::ticketView)
                .toList();
    }

    @Transactional
    public ReviewView create(long userId, String ticketNo, int rating, String content) {
        if (rating < 1 || rating > 5) {
            throw BusinessException.badRequest("INVALID_RATING", "评分必须在 1 到 5 星之间");
        }
        if (content == null || content.trim().length() < 5) {
            throw BusinessException.badRequest("REVIEW_TOO_SHORT", "观后感至少写 5 个字");
        }
        Ticket ticket = ticketMapper.selectOne(
                Wrappers.<Ticket>lambdaQuery()
                        .eq(Ticket::getTicketNo, ticketNo)
                        .eq(Ticket::getUserId, userId));
        if (ticket == null) {
            throw BusinessException.notFound("TICKET_NOT_FOUND", "票券不存在");
        }
        if (!"USED".equals(ticket.status())) {
            throw BusinessException.conflict("TICKET_NOT_USED", "只有核销后的票券可以评价");
        }
        Screening screening = screeningMapper.selectById(ticket.screeningId());
        if (screening == null) {
            throw BusinessException.notFound("SCREENING_NOT_FOUND", "场次不存在");
        }
        try {
            MovieReview review = new MovieReview(null, ticket.id(), userId, screening.movieId(),
                    screening.cinemaId(), rating, content.trim(), "ACTIVE", LocalDateTime.now(), null);
            reviewMapper.insert(review);
            return view(review);
        } catch (DuplicateKeyException ex) {
            throw BusinessException.conflict("TICKET_ALREADY_REVIEWED", "这张票已经评价过了");
        }
    }

    @Transactional(readOnly = true)
    public ReviewPage list(Long movieId, Long cinemaId, int page, int size) {
        int safePage = Math.max(1, page);
        int safeSize = Math.min(30, Math.max(1, size));
        var query = Wrappers.<MovieReview>lambdaQuery()
                .eq(MovieReview::getStatus, "ACTIVE")
                .eq(movieId != null, MovieReview::getMovieId, movieId)
                .eq(cinemaId != null, MovieReview::getCinemaId, cinemaId)
                .orderByDesc(MovieReview::getCreatedAt)
                .orderByDesc(MovieReview::getId);
        long total = reviewMapper.selectCount(query);
        query.last("LIMIT " + safeSize + " OFFSET " + ((safePage - 1) * safeSize));
        List<ReviewView> items = reviewMapper.selectList(query).stream().map(this::view).toList();
        return new ReviewPage(items, total, safePage, safeSize, aggregate(movieId, cinemaId));
    }

    @Transactional(readOnly = true)
    public List<ReviewView> mine(long userId) {
        return reviewMapper.selectList(
                        Wrappers.<MovieReview>lambdaQuery()
                                .eq(MovieReview::getUserId, userId)
                                .orderByDesc(MovieReview::getId))
                .stream().map(this::view).toList();
    }

    private ReviewAggregate aggregate(Long movieId, Long cinemaId) {
        List<MovieReview> reviews = reviewMapper.selectList(
                Wrappers.<MovieReview>lambdaQuery()
                        .eq(MovieReview::getStatus, "ACTIVE")
                        .eq(movieId != null, MovieReview::getMovieId, movieId)
                        .eq(cinemaId != null, MovieReview::getCinemaId, cinemaId));
        if (reviews.isEmpty()) {
            return new ReviewAggregate(0, BigDecimal.ZERO, 0, 0, 0, 0, 0);
        }
        long count = reviews.size();
        int[] stars = new int[6];
        int sum = 0;
        for (MovieReview review : reviews) {
            stars[review.rating()]++;
            sum += review.rating();
        }
        BigDecimal average = BigDecimal.valueOf(sum)
                .divide(BigDecimal.valueOf(count), 1, RoundingMode.HALF_UP);
        return new ReviewAggregate(count, average, stars[1], stars[2], stars[3], stars[4], stars[5]);
    }

    private ReviewView view(MovieReview review) {
        Movie movie = movieMapper.selectById(review.movieId());
        Cinema cinema = cinemaMapper.selectById(review.cinemaId());
        Ticket ticket = ticketMapper.selectById(review.ticketId());
        String nickname = review.userId() == null ? null : maskedNickname(review.userId());
        return new ReviewView(review.id(), review.movieId(), review.cinemaId(),
                movie == null ? null : movie.title(), cinema == null ? null : cinema.name(),
                nickname, review.rating(), review.content(), review.createdAt().toString(),
                ticket == null ? null : ticket.ticketNo());
    }

    private String maskedNickname(long userId) {
        String digits = String.valueOf(userId);
        if (digits.length() <= 2) {
            return "观众 " + "*".repeat(digits.length());
        }
        return "观众 " + digits.charAt(0) + "*".repeat(digits.length() - 2)
                + digits.charAt(digits.length() - 1);
    }

    private TicketView ticketView(Ticket ticket) {
        Screening screening = screeningMapper.selectById(ticket.screeningId());
        Movie movie = screening == null ? null : movieMapper.selectById(screening.movieId());
        Cinema cinema = screening == null ? null : cinemaMapper.selectById(screening.cinemaId());
        return new TicketView(ticket.ticketNo(), movie == null ? null : movie.id(),
                movie == null ? null : movie.title(), cinema == null ? null : cinema.name(),
                screening == null ? null : screening.startsAt().toString());
    }

    public record TicketView(
            String ticketNo,
            Long movieId,
            String movieTitle,
            String cinemaName,
            String startsAt) {
    }

    public record ReviewView(
            long id,
            long movieId,
            long cinemaId,
            String movieTitle,
            String cinemaName,
            String nickname,
            int rating,
            String content,
            String createdAt,
            String ticketNo) {
    }

    public record ReviewAggregate(
            long total,
            BigDecimal average,
            int oneStar,
            int twoStar,
            int threeStar,
            int fourStar,
            int fiveStar) {
    }

    public record ReviewPage(
            List<ReviewView> items,
            long total,
            int page,
            int size,
            ReviewAggregate aggregate) {
    }
}
