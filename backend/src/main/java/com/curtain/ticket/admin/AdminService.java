package com.curtain.ticket.admin;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.curtain.ticket.security.CurrentUser;
import com.curtain.ticket.booking.OrderItem;
import com.curtain.ticket.booking.OrderItemMapper;
import com.curtain.ticket.booking.TicketOrder;
import com.curtain.ticket.booking.TicketOrderMapper;
import com.curtain.ticket.common.api.BusinessException;
import com.curtain.ticket.catalog.CatalogService;
import com.curtain.ticket.catalog.Cinema;
import com.curtain.ticket.catalog.CinemaMapper;
import com.curtain.ticket.catalog.Movie;
import com.curtain.ticket.catalog.MovieMapper;
import com.curtain.ticket.scheduling.Screening;
import com.curtain.ticket.scheduling.ScreeningMapper;
import com.curtain.ticket.scheduling.ScreeningSeat;
import com.curtain.ticket.scheduling.ScreeningSeatMapper;
import com.curtain.ticket.ticketing.Ticket;
import com.curtain.ticket.ticketing.TicketMapper;
import com.curtain.ticket.review.MovieReview;
import com.curtain.ticket.review.MovieReviewMapper;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AdminService {

    private final ScreeningMapper screeningMapper;
    private final ScreeningSeatMapper seatMapper;
    private final TicketOrderMapper orderMapper;
    private final OrderItemMapper orderItemMapper;
    private final CinemaAdminMapper cinemaAdminMapper;
    private final MovieMapper movieMapper;
    private final TicketMapper ticketMapper;
    private final CinemaMapper cinemaMapper;
    private final AdminScreeningMapper adminScreeningMapper;
    private final AdminSeatMapper adminSeatMapper;
    private final MovieReviewMapper reviewMapper;

    public AdminService(
            ScreeningMapper screeningMapper,
            ScreeningSeatMapper seatMapper,
            TicketOrderMapper orderMapper,
            OrderItemMapper orderItemMapper,
            CinemaAdminMapper cinemaAdminMapper,
            MovieMapper movieMapper,
            TicketMapper ticketMapper,
            CinemaMapper cinemaMapper,
            AdminScreeningMapper adminScreeningMapper,
            AdminSeatMapper adminSeatMapper,
            MovieReviewMapper reviewMapper) {
        this.screeningMapper = screeningMapper;
        this.seatMapper = seatMapper;
        this.orderMapper = orderMapper;
        this.orderItemMapper = orderItemMapper;
        this.cinemaAdminMapper = cinemaAdminMapper;
        this.movieMapper = movieMapper;
        this.ticketMapper = ticketMapper;
        this.cinemaMapper = cinemaMapper;
        this.adminScreeningMapper = adminScreeningMapper;
        this.adminSeatMapper = adminSeatMapper;
        this.reviewMapper = reviewMapper;
    }

    @Transactional(readOnly = true)
    public List<CatalogService.CinemaView> accessibleCinemas() {
        List<Cinema> cinemas = cinemaAdminMapper.findCinemasForUser(CurrentUser.id());
        return cinemas.stream().map(cinema -> new CatalogService.CinemaView(
                cinema.id(), cinema.name(), cinema.address(), cinema.cityCode(),
                cinema.longitude(), cinema.latitude(), cinema.phone(), null)).toList();
    }

    public void assertCinemaAdminScope(long cinemaId) {
        // Hiding a button in the UI is not authorization. Every operator must have
        // an explicit cinema mapping, even when the role is CINEMA_ADMIN.
        long userId = CurrentUser.id();
        Integer count = cinemaAdminMapper.countForUserAndCinema(userId, cinemaId);
        if (count == null || count == 0) {
            throw BusinessException.forbidden("CINEMA_SCOPE_DENIED", "无权访问该影院数据");
        }
    }

    @Transactional(readOnly = true)
    public Dashboard dashboard(long cinemaId, LocalDate date) {
        assertCinemaAdminScope(cinemaId);
        LocalDate target = date == null ? LocalDate.now() : date;
        LocalDateTime from = target.atStartOfDay();
        LocalDateTime to = target.plusDays(1).atStartOfDay();
        List<Screening> screenings = screeningMapper.selectList(
                Wrappers.<Screening>lambdaQuery()
                        .eq(Screening::getCinemaId, cinemaId)
                        .ge(Screening::getStartsAt, from)
                        .lt(Screening::getStartsAt, to));
        long screeningIds = screenings.size();
        long sold = 0;
        long capacity = 0;
        for (Screening screening : screenings) {
            List<ScreeningSeat> seats = seatMapper.selectList(
                    Wrappers.<ScreeningSeat>lambdaQuery()
                            .eq(ScreeningSeat::getScreeningId, screening.id()));
            sold += seats.stream().filter(seat -> "SOLD".equals(seat.status())).count();
            capacity += seats.stream()
                    .filter(seat -> !"DISABLED".equals(seat.status())).count();
        }

        long revenue = 0;
        long pendingPayment = 0;
        List<Long> screeningIdsList = screenings.stream().map(Screening::getId).toList();
        if (!screeningIdsList.isEmpty()) {
            List<TicketOrder> orders = orderMapper.selectList(
                    Wrappers.<TicketOrder>lambdaQuery()
                            .in(TicketOrder::getScreeningId, screeningIdsList));
            revenue = orders.stream()
                    .filter(order -> List.of("PAID", "TICKET_ISSUED", "USED").contains(order.status()))
                    .mapToLong(TicketOrder::getTotalAmount)
                    .sum();
            pendingPayment = orders.stream()
                    .filter(order -> "PENDING_PAYMENT".equals(order.status()))
                    .count();
        }
        long pendingPickup = 0;
        if (!screeningIdsList.isEmpty()) {
            pendingPickup = ticketMapper.selectCount(
                    Wrappers.<Ticket>lambdaQuery()
                            .in(Ticket::getScreeningId, screeningIdsList)
                            .eq(Ticket::getStatus, "ISSUED"));
        }
        long expiredPayment = 0;
        if (!screeningIdsList.isEmpty()) {
            expiredPayment = orderMapper.selectCount(
                    Wrappers.<TicketOrder>lambdaQuery()
                            .in(TicketOrder::getScreeningId, screeningIdsList)
                            .eq(TicketOrder::getStatus, "PENDING_PAYMENT")
                            .lt(TicketOrder::getExpiresAt, LocalDateTime.now()));
        }
        return new Dashboard(cinemaId, target.toString(), screeningIds, sold, revenue,
                new AdminMetrics(pendingPickup, pendingPayment, expiredPayment,
                        capacity == 0 ? 0 : Math.round((sold * 1000.0) / capacity) / 10.0));
    }

    @Transactional(readOnly = true)
    public List<AdminOrderView> orders(
            long cinemaId, LocalDate date, String status, String query) {
        assertCinemaAdminScope(cinemaId);
        LocalDate target = date == null ? LocalDate.now() : date;
        LocalDateTime from = target.equals(LocalDate.now())
                ? LocalDateTime.now()
                : target.atStartOfDay();
        LocalDateTime to = target.plusDays(1).atStartOfDay();
        List<Screening> screenings = screeningMapper.selectList(
                Wrappers.<Screening>lambdaQuery()
                        .eq(Screening::getCinemaId, cinemaId)
                        .ge(Screening::getStartsAt, from)
                        .lt(Screening::getStartsAt, to));
        List<Long> ids = screenings.stream().map(Screening::getId).toList();
        if (ids.isEmpty()) {
            return List.of();
        }
        String normalizedQuery = query == null ? "" : query.trim();
        return orderMapper.selectList(
                        Wrappers.<TicketOrder>lambdaQuery()
                                .in(TicketOrder::getScreeningId, ids)
                                .eq(status != null && !status.isBlank(),
                                        TicketOrder::getStatus, status)
                                .and(!normalizedQuery.isEmpty(), wrapper -> wrapper
                                        .like(TicketOrder::getOrderNo, normalizedQuery)
                                        .or().like(TicketOrder::getContactPhone, normalizedQuery))
                                .orderByDesc(TicketOrder::getId))
                .stream()
                .map(order -> {
                    List<OrderItem> items = orderItemMapper.selectList(
                            Wrappers.<OrderItem>lambdaQuery().eq(OrderItem::getOrderId, order.id()));
                    Screening screening = screenings.stream()
                            .filter(item -> item.id().equals(order.screeningId()))
                            .findFirst().orElse(null);
                    Movie movie = screening == null ? null : movieMapper.selectById(screening.movieId());
                    return new AdminOrderView(order.orderNo(), order.screeningId(), order.status(),
                            order.originalAmount(), order.discountAmount(), order.totalAmount(), order.contactName(),
                            order.contactPhone(),
                            items.stream().map(OrderItem::getSeatLabel).toList(),
                            movie == null ? null : movie.title(),
                            screening == null ? null : screening.startsAt().toString(),
                            order.paidAt() == null ? null : order.paidAt().toString(),
                            order.createdAt() == null ? null : order.createdAt().toString());
                }).toList();
    }

    @Transactional(readOnly = true)
    public AdminOrderView order(long cinemaId, String orderNo) {
        assertCinemaAdminScope(cinemaId);
        TicketOrder order = orderMapper.selectOne(
                Wrappers.<TicketOrder>lambdaQuery()
                        .eq(TicketOrder::getOrderNo, orderNo));
        if (order == null) {
            throw BusinessException.notFound("ORDER_NOT_FOUND", "订单不存在");
        }
        Screening screening = screeningMapper.selectById(order.screeningId());
        if (screening == null || !screening.cinemaId().equals(cinemaId)) {
            throw BusinessException.forbidden("CINEMA_SCOPE_DENIED", "无权查看该订单");
        }
        Movie movie = movieMapper.selectById(screening.movieId());
        List<OrderItem> items = orderItemMapper.selectList(
                Wrappers.<OrderItem>lambdaQuery().eq(OrderItem::getOrderId, order.id()));
        return new AdminOrderView(order.orderNo(), order.screeningId(), order.status(),
                order.originalAmount(), order.discountAmount(), order.totalAmount(),
                order.contactName(), order.contactPhone(),
                items.stream().map(OrderItem::getSeatLabel).toList(),
                movie == null ? null : movie.title(),
                screening.startsAt().toString(),
                order.paidAt() == null ? null : order.paidAt().toString(),
                order.createdAt() == null ? null : order.createdAt().toString());
    }

    @Transactional(readOnly = true)
    public List<ScreeningRow> screenings(long cinemaId, LocalDate date) {
        assertCinemaAdminScope(cinemaId);
        LocalDate target = date == null ? LocalDate.now() : date;
        LocalDateTime from = target.atStartOfDay();
        LocalDateTime to = target.plusDays(1).atStartOfDay();
        return adminScreeningMapper.findByCinemaAndWindow(cinemaId, from, to).stream()
                .map(screening -> {
                    Movie movie = movieMapper.selectById(screening.movieId());
                    HallRow hall = cinemaAdminMapper.findHalls(cinemaId).stream()
                            .filter(item -> item.id().equals(screening.hallId()))
                            .findFirst().orElse(null);
                    List<ScreeningSeat> seats = seatMapper.selectList(
                            Wrappers.<ScreeningSeat>lambdaQuery()
                                    .eq(ScreeningSeat::getScreeningId, screening.id()));
                    long sold = seats.stream().filter(seat -> "SOLD".equals(seat.status())).count();
                    long available = seats.stream().filter(seat -> "AVAILABLE".equals(seat.status())).count();
                    long capacity = seats.stream().filter(seat -> !"DISABLED".equals(seat.status())).count();
                    return new ScreeningRow(screening.id(), screening.movieId(),
                            movie == null ? "影片" : movie.title(), screening.hallId(),
                            hall == null ? "影厅" : hall.name(), screening.startsAt().toString(),
                            screening.endsAt().toString(), screening.language(), screening.format(),
                            screening.basePrice(),
                            screening.status(), seats.size(), sold, available,
                            capacity == 0 ? 0 : Math.round((sold * 1000.0) / capacity) / 10.0);
                }).toList();
    }

    @Transactional(readOnly = true)
    public ScreeningSeatView screeningSeats(long cinemaId, long screeningId) {
        assertCinemaAdminScope(cinemaId);
        Screening screening = screeningMapper.selectById(screeningId);
        if (screening == null || !screening.cinemaId().equals(cinemaId)) {
            throw BusinessException.forbidden("CINEMA_SCOPE_DENIED", "无权查看该场次座位");
        }
        List<ScreeningSeat> seats = seatMapper.selectList(
                Wrappers.<ScreeningSeat>lambdaQuery()
                        .eq(ScreeningSeat::getScreeningId, screeningId)
                        .orderByAsc(ScreeningSeat::getRowNo)
                        .orderByAsc(ScreeningSeat::getColumnNo));
        Movie movie = movieMapper.selectById(screening.movieId());
        return new ScreeningSeatView(screeningId,
                movie == null ? "影片" : movie.title(), screening.startsAt().toString(),
                seats.stream().map(seat -> new ScreeningSeatCell(
                        seat.id(), seat.rowNo(), seat.columnNo(), seat.seatLabel(),
                        seat.price(), seat.status())).toList());
    }

    @Transactional(readOnly = true)
    public List<HallView> halls(long cinemaId) {
        assertCinemaAdminScope(cinemaId);
        return cinemaAdminMapper.findHalls(cinemaId).stream()
                .map(hall -> new HallView(hall.id(), hall.name(), hall.seatRows(),
                        hall.seatColumns(), hall.screenType(), hall.seatRows() * hall.seatColumns()))
                .toList();
    }

    @Transactional
    public HallView createHall(
            long cinemaId, String name, int seatRows, int seatColumns, String screenType) {
        assertCinemaAdminScope(cinemaId);
        if (name == null || name.isBlank()) {
            throw BusinessException.badRequest("HALL_NAME_REQUIRED", "请填写影厅名称");
        }
        String normalizedName = name.trim();
        boolean duplicate = cinemaAdminMapper.findHalls(cinemaId).stream()
                .anyMatch(hall -> hall.name().equalsIgnoreCase(normalizedName));
        if (duplicate) {
            throw BusinessException.conflict("HALL_NAME_EXISTS", "该影院已有同名影厅");
        }
        cinemaAdminMapper.insertHall(cinemaId, normalizedName, seatRows, seatColumns,
                screenType == null || screenType.isBlank() ? "STANDARD" : screenType.trim());
        HallRow hall = cinemaAdminMapper.findHalls(cinemaId).stream()
                .filter(item -> item.name().equalsIgnoreCase(normalizedName))
                .findFirst().orElseThrow();
        cinemaAdminMapper.insertHallSeats(hall.id(), seatRows, seatColumns);
        return toHallView(hall);
    }

    @Transactional
    public HallView updateHall(
            long cinemaId, long hallId, String name, int seatRows, int seatColumns,
            String screenType) {
        assertCinemaAdminScope(cinemaId);
        HallRow hall = cinemaAdminMapper.findHalls(cinemaId).stream()
                .filter(item -> item.id().equals(hallId))
                .findFirst()
                .orElseThrow(() -> BusinessException.notFound(
                        "HALL_NOT_FOUND", "影厅不存在或不属于当前影院"));
        if (name == null || name.isBlank()) {
            throw BusinessException.badRequest("HALL_NAME_REQUIRED", "请填写影厅名称");
        }
        String normalizedName = name.trim();
        boolean duplicate = cinemaAdminMapper.findHalls(cinemaId).stream()
                .anyMatch(item -> !item.id().equals(hallId)
                        && item.name().equalsIgnoreCase(normalizedName));
        if (duplicate) {
            throw BusinessException.conflict("HALL_NAME_EXISTS", "该影院已有同名影厅");
        }
        boolean layoutChanged = hall.seatRows() != seatRows || hall.seatColumns() != seatColumns;
        long snapshotCount = cinemaAdminMapper.countHallSnapshots(hallId);
        if (layoutChanged && snapshotCount > 0) {
            throw BusinessException.conflict(
                    "HALL_LAYOUT_IN_USE", "该影厅已有场次座位快照，暂不能调整座位规模");
        }
        cinemaAdminMapper.updateHall(hallId, normalizedName, seatRows, seatColumns,
                screenType == null || screenType.isBlank() ? "STANDARD" : screenType.trim());
        if (layoutChanged) {
            cinemaAdminMapper.deleteHallSeats(hallId);
            cinemaAdminMapper.insertHallSeats(hallId, seatRows, seatColumns);
        }
        HallRow updated = cinemaAdminMapper.findHalls(cinemaId).stream()
                .filter(item -> item.id().equals(hallId))
                .findFirst().orElseThrow();
        return toHallView(updated);
    }

    @Transactional(readOnly = true)
    public List<CheckinView> checkins(long cinemaId) {
        assertCinemaAdminScope(cinemaId);
        return cinemaAdminMapper.findCheckins(cinemaId).stream()
                .map(row -> new CheckinView(row.getTicketNo(), row.getMovieTitle(),
                        row.getSeatLabel(), row.getOperatorName(), row.getCheckedAt()))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ReviewModerationView> reviews(long cinemaId) {
        assertCinemaAdminScope(cinemaId);
        return reviewMapper.selectList(
                        Wrappers.<MovieReview>lambdaQuery()
                                .eq(MovieReview::getCinemaId, cinemaId)
                                .orderByDesc(MovieReview::getId))
                .stream()
                .map(review -> {
                    Movie movie = movieMapper.selectById(review.movieId());
                    return new ReviewModerationView(review.id(), movie == null ? "影片" : movie.title(),
                            review.rating(), review.content(), review.status(),
                            review.createdAt().toString());
                })
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ReviewModerationView> reviews(long cinemaId, long movieId) {
        assertCinemaAdminScope(cinemaId);
        return reviewMapper.selectList(
                        Wrappers.<MovieReview>lambdaQuery()
                                .eq(MovieReview::getCinemaId, cinemaId)
                                .eq(MovieReview::getMovieId, movieId)
                                .orderByDesc(MovieReview::getId))
                .stream()
                .map(review -> {
                    Movie movie = movieMapper.selectById(review.movieId());
                    return new ReviewModerationView(review.id(),
                            movie == null ? "影片" : movie.title(),
                            review.rating(), review.content(), review.status(),
                            review.createdAt().toString());
                })
                .toList();
    }

    @Transactional
    public void updateReviewStatus(long cinemaId, long reviewId, String status) {
        assertCinemaAdminScope(cinemaId);
        if (!List.of("ACTIVE", "HIDDEN").contains(status)) {
            throw BusinessException.badRequest("REVIEW_STATUS_INVALID", "点评状态不正确");
        }
        MovieReview review = reviewMapper.selectById(reviewId);
        if (review == null || !review.cinemaId().equals(cinemaId)) {
            throw BusinessException.forbidden("CINEMA_SCOPE_DENIED", "无权管理该点评");
        }
        review.setStatus(status);
        reviewMapper.updateById(review);
    }

    @Transactional(readOnly = true)
    public StatisticsView statistics(long cinemaId, LocalDate fromDate, LocalDate toDate) {
        assertCinemaAdminScope(cinemaId);
        LocalDate end = toDate == null ? (fromDate == null ? LocalDate.now() : fromDate) : toDate;
        LocalDate start = fromDate == null ? end.minusDays(6) : fromDate;
        if (start.isAfter(end)) {
            throw BusinessException.badRequest("STATISTICS_RANGE_INVALID", "开始日期不能晚于结束日期");
        }
        if (end.isAfter(start.plusDays(92))) {
            throw BusinessException.badRequest("STATISTICS_RANGE_TOO_LARGE", "统计范围最多 93 天");
        }
        LocalDateTime from = start.atStartOfDay();
        LocalDateTime to = end.plusDays(1).atStartOfDay();
        List<Screening> screenings = screeningMapper.selectList(
                Wrappers.<Screening>lambdaQuery()
                        .eq(Screening::getCinemaId, cinemaId)
                        .ge(Screening::getStartsAt, from)
                        .lt(Screening::getStartsAt, to));
        List<Long> screeningIds = screenings.stream().map(Screening::getId).toList();
        List<TicketOrder> orders = screeningIds.isEmpty() ? List.of()
                : orderMapper.selectList(
                        Wrappers.<TicketOrder>lambdaQuery()
                                .in(TicketOrder::getScreeningId, screeningIds));
        Map<Long, Screening> screeningMap = new LinkedHashMap<>();
        screenings.forEach(item -> screeningMap.put(item.id(), item));
        Map<String, Long> daily = new LinkedHashMap<>();
        for (LocalDate day = start; !day.isAfter(end); day = day.plusDays(1)) {
            daily.put(day.toString(), 0L);
        }
        Map<Long, Long> movieRevenue = new LinkedHashMap<>();
        for (TicketOrder order : orders) {
            if (!List.of("PAID", "TICKET_ISSUED", "USED").contains(order.status())) {
                continue;
            }
            Screening screening = screeningMap.get(order.screeningId());
            if (screening == null) {
                continue;
            }
            daily.computeIfPresent(screening.startsAt().toLocalDate().toString(),
                    (key, value) -> value + order.totalAmount());
            movieRevenue.merge(screening.movieId(), (long) order.totalAmount(), Long::sum);
        }
        List<MovieRankView> movieRanking = movieRevenue.entrySet().stream()
                .sorted(Map.Entry.<Long, Long>comparingByValue(Comparator.reverseOrder()))
                .map(entry -> {
                    Movie movie = movieMapper.selectById(entry.getKey());
                    return new MovieRankView(movie == null ? "影片" : movie.title(), entry.getValue());
                })
                .toList();
        List<HallOccupancyView> halls = cinemaAdminMapper.findHalls(cinemaId).stream().map(hall -> {
            long sold = 0;
            long capacity = 0;
            for (Screening screening : screenings) {
                if (!screening.hallId().equals(hall.id())) {
                    continue;
                }
                List<ScreeningSeat> seats = seatMapper.selectList(
                        Wrappers.<ScreeningSeat>lambdaQuery()
                                .eq(ScreeningSeat::getScreeningId, screening.id()));
                sold += seats.stream().filter(seat -> "SOLD".equals(seat.status())).count();
                capacity += seats.stream()
                        .filter(seat -> !"DISABLED".equals(seat.status())).count();
            }
            double rate = capacity == 0 ? 0 : Math.round((sold * 1000.0) / capacity) / 10.0;
            return new HallOccupancyView(hall.name(), sold, capacity, rate);
        }).toList();
        long revenue = orders.stream()
                .filter(order -> List.of("PAID", "TICKET_ISSUED", "USED").contains(order.status()))
                .mapToLong(TicketOrder::getTotalAmount).sum();
        long ticketSold = orders.stream()
                .filter(order -> List.of("PAID", "TICKET_ISSUED", "USED").contains(order.status()))
                .mapToLong(order -> orderItemMapper.selectCount(
                        Wrappers.<OrderItem>lambdaQuery().eq(OrderItem::getOrderId, order.id())))
                .sum();
        return new StatisticsView(start.toString(), end.toString(), revenue, ticketSold,
                daily.entrySet().stream()
                        .map(entry -> new DailyRevenueView(entry.getKey(), entry.getValue())).toList(),
                movieRanking, halls);
    }

    private HallView toHallView(HallRow hall) {
        return new HallView(hall.id(), hall.name(), hall.seatRows(), hall.seatColumns(),
                hall.screenType(), hall.seatRows() * hall.seatColumns());
    }

    @Transactional
    public ScreeningRow createScreening(
            long cinemaId, long movieId, long hallId, LocalDateTime startsAt, int basePrice,
            String language, String format) {
        assertCinemaAdminScope(cinemaId);
        Cinema cinema = cinemaMapper.selectById(cinemaId);
        Movie movie = movieMapper.selectById(movieId);
        HallRow hall = cinemaAdminMapper.findHalls(cinemaId).stream()
                .filter(item -> item.id().equals(hallId))
                .findFirst().orElse(null);
        if (cinema == null || movie == null || hall == null) {
            throw BusinessException.badRequest("SCREENING_REFERENCE_INVALID", "影片或影厅不属于当前影院");
        }
        if ("OFFLINE".equals(movie.status())) {
            throw BusinessException.conflict("MOVIE_OFFLINE", "影片已下架，不能创建新场次");
        }
        LocalDateTime endsAt = startsAt.plusMinutes(movie.durationMinutes());
        if (!startsAt.isAfter(LocalDateTime.now())) {
            throw BusinessException.badRequest("SCREENING_START_PAST", "开场时间必须晚于当前时间");
        }
        if (adminScreeningMapper.countConflicts(hallId, startsAt, endsAt, null) > 0) {
            throw BusinessException.conflict("HALL_TIME_CONFLICT", "该影厅在此时间段已有场次");
        }
        Screening screening = new Screening(null, movieId, cinemaId, hallId, startsAt, endsAt,
                language == null || language.isBlank() ? "国语" : language,
                format == null || format.isBlank() ? "2D" : format, basePrice, "ON_SALE");
        screeningMapper.insert(screening);
        adminSeatMapper.createSnapshot(screening.id(), hallId, basePrice);
        return screenings(cinemaId, startsAt.toLocalDate()).stream()
                .filter(row -> row.id() == screening.id())
                .findFirst().orElseThrow();
    }

    @Transactional
    public void closeScreening(long cinemaId, long screeningId) {
        assertCinemaAdminScope(cinemaId);
        Screening screening = screeningMapper.selectById(screeningId);
        if (screening == null || !screening.cinemaId().equals(cinemaId)) {
            throw BusinessException.forbidden("CINEMA_SCOPE_DENIED", "无权操作该场次");
        }
        if ("CLOSED".equals(screening.status())) {
            return;
        }
        long sold = seatMapper.selectCount(
                Wrappers.<ScreeningSeat>lambdaQuery()
                        .eq(ScreeningSeat::getScreeningId, screeningId)
                        .eq(ScreeningSeat::getStatus, "SOLD"));
        if (sold > 0) {
            throw BusinessException.conflict("SCREENING_HAS_SOLD_SEATS", "已有售出座位，不能直接停售");
        }
        screening.setStatus("CLOSED");
        screeningMapper.updateById(screening);
    }

    @Transactional
    public ScreeningRow updateScreening(
            long cinemaId, long screeningId, long movieId, long hallId,
            LocalDateTime startsAt, int basePrice, String language, String format) {
        assertCinemaAdminScope(cinemaId);
        Screening existing = screeningMapper.selectById(screeningId);
        if (existing == null || !existing.cinemaId().equals(cinemaId)) {
            throw BusinessException.forbidden("CINEMA_SCOPE_DENIED", "无权操作该场次");
        }
        if (!"ON_SALE".equals(existing.status())) {
            throw BusinessException.conflict("SCREENING_NOT_EDITABLE", "已停售场次不能编辑");
        }
        long sold = seatMapper.selectCount(
                Wrappers.<ScreeningSeat>lambdaQuery()
                        .eq(ScreeningSeat::getScreeningId, screeningId)
                        .eq(ScreeningSeat::getStatus, "SOLD"));
        if (sold > 0) {
            throw BusinessException.conflict("SCREENING_ALREADY_STARTED",
                    "已有售票的场次不能修改关键信息，只能停售");
        }
        Movie movie = movieMapper.selectById(movieId);
        HallRow hall = cinemaAdminMapper.findHalls(cinemaId).stream()
                .filter(item -> item.id().equals(hallId))
                .findFirst().orElse(null);
        if (movie == null || hall == null) {
            throw BusinessException.badRequest("SCREENING_REFERENCE_INVALID", "影片或影厅不属于当前影院");
        }
        if ("OFFLINE".equals(movie.status())) {
            throw BusinessException.conflict("MOVIE_OFFLINE", "影片已下架，不能排入新场次");
        }
        LocalDateTime endsAt = startsAt.plusMinutes(movie.durationMinutes());
        if (!startsAt.isAfter(LocalDateTime.now())) {
            throw BusinessException.badRequest("SCREENING_START_PAST", "开场时间必须晚于当前时间");
        }
        if (adminScreeningMapper.countConflicts(hallId, startsAt, endsAt, screeningId) > 0) {
            throw BusinessException.conflict("HALL_TIME_CONFLICT", "该影厅在此时间段已有场次");
        }
        long seatCount = seatMapper.selectCount(
                Wrappers.<ScreeningSeat>lambdaQuery()
                        .eq(ScreeningSeat::getScreeningId, screeningId));
        boolean hallChanged = !existing.hallId().equals(hallId);
        if (hallChanged) {
            long hallSeatCount = cinemaAdminMapper.countHallSeats(hallId);
            if (hallSeatCount != seatCount) {
                throw BusinessException.conflict(
                        "HALL_LAYOUT_MISMATCH",
                        "目标影厅座位数与本场次座位快照不一致，不能直接修改影厅");
            }
        }
        existing.setMovieId(movieId);
        existing.setHallId(hallId);
        existing.setStartsAt(startsAt);
        existing.setEndsAt(endsAt);
        existing.setBasePrice(basePrice);
        existing.setLanguage(language == null || language.isBlank() ? "国语" : language);
        existing.setFormat(format == null || format.isBlank() ? "2D" : format);
        screeningMapper.updateById(existing);
        adminSeatMapper.repriceAvailableSeats(screeningId, basePrice);
        return screenings(cinemaId, startsAt.toLocalDate()).stream()
                .filter(row -> row.id() == screeningId)
                .findFirst().orElseThrow();
    }

    @Transactional
    public void assertCinemaAccess(long cinemaId, long screeningId) {
        Screening screening = screeningMapper.selectById(screeningId);
        if (screening == null || !screening.cinemaId().equals(cinemaId)) {
            throw BusinessException.forbidden("CINEMA_SCOPE_DENIED", "无权访问该影院数据");
        }
    }

    public record Dashboard(
            long cinemaId,
            String date,
            long screeningCount,
            long soldSeatCount,
            long revenueAmount,
            AdminMetrics metrics) {
    }

    public record AdminOrderView(
            String orderNo,
            long screeningId,
            String status,
            int originalAmount,
            int discountAmount,
            int totalAmount,
            String contactName,
            String contactPhone,
            List<String> seats,
            String movieTitle,
            String startsAt,
            String paidAt,
            String createdAt) {
    }

    public record ScreeningRow(
            long id,
            long movieId,
            String movieTitle,
            long hallId,
            String hallName,
            String startsAt,
            String endsAt,
            String language,
            String format,
            int basePrice,
            String status,
            long seatCount,
            long soldCount,
            long availableCount,
            double occupancyRate) {
    }

    public record ScreeningSeatView(
            long screeningId,
            String movieTitle,
            String startsAt,
            List<ScreeningSeatCell> seats) {
    }

    public record ScreeningSeatCell(
            long id,
            int row,
            int column,
            String label,
            int price,
            String status) {
    }

    public record HallView(
            long id,
            String name,
            int seatRows,
            int seatColumns,
            String screenType,
            int seatCount) {
    }

    public record CheckinView(
            String ticketNo,
            String movieTitle,
            String seatLabel,
            String operatorName,
            String checkedAt) {
    }

    public record ReviewModerationView(
            long id,
            String movieTitle,
            int rating,
            String content,
            String status,
            String createdAt) {
    }

    public record StatisticsView(
            String from,
            String to,
            long revenueAmount,
            long ticketCount,
            List<DailyRevenueView> daily,
            List<MovieRankView> movies,
            List<HallOccupancyView> halls) {
    }

    public record DailyRevenueView(String date, long revenueAmount) {
    }

    public record MovieRankView(String title, long revenueAmount) {
    }

    public record HallOccupancyView(
            String hallName, long soldCount, long capacity, double occupancyRate) {
    }
}

