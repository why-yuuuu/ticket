package com.curtain.ticket.ticketing;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.curtain.ticket.booking.OrderItem;
import com.curtain.ticket.booking.OrderItemMapper;
import com.curtain.ticket.booking.TicketOrderMapper;
import com.curtain.ticket.catalog.Cinema;
import com.curtain.ticket.catalog.CinemaMapper;
import com.curtain.ticket.catalog.Movie;
import com.curtain.ticket.catalog.MovieMapper;
import com.curtain.ticket.common.api.BusinessException;
import com.curtain.ticket.scheduling.Screening;
import com.curtain.ticket.scheduling.ScreeningMapper;
import com.curtain.ticket.admin.CinemaAdminMapper;
import com.curtain.ticket.security.CurrentUser;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TicketingService {

    private final TicketMapper ticketMapper;
    private final CheckinMapper checkinMapper;
    private final ScreeningMapper screeningMapper;
    private final CinemaMapper cinemaMapper;
    private final CinemaAdminMapper cinemaAdminMapper;
    private final OrderItemMapper orderItemMapper;
    private final MovieMapper movieMapper;
    private final TicketOrderMapper orderMapper;

    public TicketingService(
            TicketMapper ticketMapper,
            CheckinMapper checkinMapper,
            ScreeningMapper screeningMapper,
            CinemaMapper cinemaMapper,
            CinemaAdminMapper cinemaAdminMapper,
            OrderItemMapper orderItemMapper,
            MovieMapper movieMapper,
            TicketOrderMapper orderMapper) {
        this.ticketMapper = ticketMapper;
        this.checkinMapper = checkinMapper;
        this.screeningMapper = screeningMapper;
        this.cinemaMapper = cinemaMapper;
        this.cinemaAdminMapper = cinemaAdminMapper;
        this.orderItemMapper = orderItemMapper;
        this.movieMapper = movieMapper;
        this.orderMapper = orderMapper;
    }

    @Transactional(readOnly = true)
    public List<TicketView> mine(long userId) {
        return ticketMapper.selectList(
                        Wrappers.<Ticket>lambdaQuery()
                                .eq(Ticket::getUserId, userId)
                                .orderByDesc(Ticket::getId))
                .stream().map(this::view).toList();
    }

    @Transactional(readOnly = true)
    public TicketView get(long userId, String ticketNo) {
        Ticket ticket = ticketMapper.selectOne(
                Wrappers.<Ticket>lambdaQuery()
                        .eq(Ticket::getTicketNo, ticketNo)
                        .eq(Ticket::getUserId, userId));
        if (ticket == null) {
            throw BusinessException.notFound("TICKET_NOT_FOUND", "票券不存在");
        }
        return view(ticket);
    }

    @Transactional
    public CheckinResult checkin(long operatorId, String pickupCode, long cinemaId) {
        Cinema cinema = requireOperatorCinema(operatorId, cinemaId);
        Ticket ticket = ticketMapper.selectOne(
                Wrappers.<Ticket>lambdaQuery().eq(Ticket::getPickupCode, pickupCode));
        if (ticket == null) {
            throw BusinessException.notFound("TICKET_NOT_FOUND", "票券不存在");
        }
        CheckinResult result = checkinTicket(operatorId, ticket, cinema);
        syncOrderStatus(ticket.id(), null);
        return result;
    }

    @Transactional
    public CheckinResult checkinOrder(long operatorId, String orderNo, long cinemaId) {
        Cinema cinema = requireOperatorCinema(operatorId, cinemaId);
        List<Ticket> tickets = ticketMapper.findIssuedByOrderNo(orderNo);
        if (tickets.isEmpty()) {
            Ticket existing = ticketMapper.findAnyByOrderNo(orderNo).stream().findFirst().orElse(null);
            if (existing == null) {
                throw BusinessException.notFound("ORDER_NOT_FOUND", "订单不存在");
            }
            throw BusinessException.conflict("TICKETS_NOT_CHECKINNABLE", "该订单没有待核销票券");
        }
        for (Ticket ticket : tickets) {
            Screening ticketScreening = screeningMapper.selectById(ticket.screeningId());
            if (ticketScreening == null || !ticketScreening.cinemaId().equals(cinemaId)) {
                throw BusinessException.forbidden("WRONG_CINEMA", "该订单不属于当前影院");
            }
        }
        CheckinResult result = null;
        for (Ticket ticket : tickets) {
            result = checkinTicket(operatorId, ticket, cinema);
        }
        syncOrderStatus(tickets.get(0).id(), null);
        return result;
    }

    private Cinema requireOperatorCinema(long operatorId, long cinemaId) {
        Cinema cinema = cinemaMapper.selectById(cinemaId);
        if (cinema == null || !"ACTIVE".equals(cinema.status())) {
            throw BusinessException.notFound("CINEMA_NOT_FOUND", "影院不存在");
        }
        Integer mapped = cinemaAdminMapper.countForUserAndCinema(operatorId, cinemaId);
        if (mapped == null || mapped == 0) {
            throw BusinessException.forbidden("CINEMA_SCOPE_DENIED", "无权在该影院核销票券");
        }
        return cinema;
    }

    private CheckinResult checkinTicket(long operatorId, Ticket ticket, Cinema cinema) {
        if ("USED".equals(ticket.status())) {
            throw BusinessException.conflict("TICKET_ALREADY_USED", "该票已核销");
        }
        Screening screening = screeningMapper.selectById(ticket.screeningId());
        if (screening == null || (cinema != null && !screening.cinemaId().equals(cinema.id()))) {
            throw BusinessException.forbidden("WRONG_CINEMA", "该票不属于当前影院");
        }
        int updated = ticketMapper.markUsed(ticket.id(), LocalDateTime.now());
        if (updated != 1) {
            throw BusinessException.conflict("TICKET_ALREADY_USED", "该票已核销");
        }
        checkinMapper.insert(new Checkin(
                null, ticket.id(), operatorId, screening.cinemaId(), LocalDateTime.now(), "SUCCESS"));
        return new CheckinResult(ticket.ticketNo(), "USED", LocalDateTime.now().toString());
    }

    private void syncOrderStatus(long ticketId, Long knownOrderId) {
        Long orderId = knownOrderId == null
                ? ticketMapper.findOrderIdForTicket(ticketId)
                : knownOrderId;
        if (orderId != null && ticketMapper.countUnusedForOrder(orderId) == 0) {
            orderMapper.markUsed(orderId);
        }
    }

    private TicketView view(Ticket ticket) {
        OrderItem item = orderItemMapper.selectById(ticket.orderItemId());
        Screening screening = screeningMapper.selectById(ticket.screeningId());
        Movie movie = screening == null ? null : movieMapper.selectById(screening.movieId());
        Cinema cinema = screening == null ? null : cinemaMapper.selectById(screening.cinemaId());
        return new TicketView(ticket.ticketNo(), ticket.pickupCode(), ticket.status(),
                ticket.screeningId(), item == null ? null : item.seatLabel(),
                movie == null ? null : movie.id(), movie == null ? null : movie.title(),
                cinema == null ? null : cinema.id(), cinema == null ? null : cinema.name(),
                screening == null ? null : screening.startsAt().toString(),
                screening == null ? null : screening.format(),
                ticket.issuedAt().toString());
    }

    public record TicketView(
            String ticketNo,
            String pickupCode,
            String status,
            Long screeningId,
            String seatLabel,
            Long movieId,
            String movieTitle,
            Long cinemaId,
            String cinemaName,
            String startsAt,
            String format,
            String issuedAt) {
    }

    public record CheckinResult(String ticketNo, String status, String checkedAt) {
    }
}

