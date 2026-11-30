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
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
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
            AdminSeatMapper adminSeatMapper) {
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
        return new Dashboard(cinemaId, target.toString(), screeningIds, sold, revenue,
                new AdminMetrics(pendingPickup, pendingPayment, 0,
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
                            screening.endsAt().toString(), screening.format(), screening.basePrice(),
                            screening.status(), seats.size(), sold, available,
                            capacity == 0 ? 0 : Math.round((sold * 1000.0) / capacity) / 10.0);
                }).toList();
    }

    @Transactional(readOnly = true)
    public List<HallView> halls(long cinemaId) {
        assertCinemaAdminScope(cinemaId);
        return cinemaAdminMapper.findHalls(cinemaId).stream()
                .map(hall -> new HallView(hall.id(), hall.name(), hall.seatRows(),
                        hall.seatColumns(), hall.screenType(), hall.seatRows() * hall.seatColumns()))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<CheckinView> checkins(long cinemaId) {
        assertCinemaAdminScope(cinemaId);
        return cinemaAdminMapper.findCheckins(cinemaId).stream()
                .map(row -> new CheckinView(row.getTicketNo(), row.getMovieTitle(),
                        row.getSeatLabel(), row.getOperatorName(), row.getCheckedAt()))
                .toList();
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
            String format,
            int basePrice,
            String status,
            long seatCount,
            long soldCount,
            long availableCount,
            double occupancyRate) {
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
}

