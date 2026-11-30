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
import com.curtain.ticket.scheduling.Screening;
import com.curtain.ticket.scheduling.ScreeningMapper;
import com.curtain.ticket.scheduling.ScreeningSeat;
import com.curtain.ticket.scheduling.ScreeningSeatMapper;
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
    private final CinemaMapper cinemaMapper;

    public AdminService(
            ScreeningMapper screeningMapper,
            ScreeningSeatMapper seatMapper,
            TicketOrderMapper orderMapper,
            OrderItemMapper orderItemMapper,
            CinemaAdminMapper cinemaAdminMapper,
            CinemaMapper cinemaMapper) {
        this.screeningMapper = screeningMapper;
        this.seatMapper = seatMapper;
        this.orderMapper = orderMapper;
        this.orderItemMapper = orderItemMapper;
        this.cinemaAdminMapper = cinemaAdminMapper;
        this.cinemaMapper = cinemaMapper;
    }

    @Transactional(readOnly = true)
    public List<CatalogService.CinemaView> accessibleCinemas() {
        List<Cinema> cinemas;
        if (isPlatformAdmin()) {
            cinemas = cinemaMapper.selectList(
                    Wrappers.<Cinema>lambdaQuery()
                            .eq(Cinema::getStatus, "ACTIVE")
                            .orderByAsc(Cinema::getId));
        } else {
            cinemas = cinemaAdminMapper.findCinemasForUser(CurrentUser.id());
        }
        return cinemas.stream().map(cinema -> new CatalogService.CinemaView(
                cinema.id(), cinema.name(), cinema.address(), cinema.cityCode(),
                cinema.longitude(), cinema.latitude(), cinema.phone(), null)).toList();
    }

    public void assertCinemaAdminScope(long cinemaId) {
        // Platform administrators can inspect any cinema. Cinema operators need an
        // explicit cinema_admin mapping; hiding a button in the UI is not authorization.
        if (isPlatformAdmin()) {
            return;
        }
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
        long revenue = 0;
        for (Screening screening : screenings) {
            List<ScreeningSeat> seats = seatMapper.selectList(
                    Wrappers.<ScreeningSeat>lambdaQuery()
                            .eq(ScreeningSeat::getScreeningId, screening.id()));
            sold += seats.stream().filter(seat -> "SOLD".equals(seat.status())).count();
            revenue += seats.stream().filter(seat -> "SOLD".equals(seat.status()))
                    .mapToLong(ScreeningSeat::getPrice).sum();
        }
        return new Dashboard(cinemaId, target.toString(), screeningIds, sold, revenue);
    }

    @Transactional(readOnly = true)
    public List<AdminOrderView> orders(long cinemaId, LocalDate date) {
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
        return orderMapper.selectList(
                        Wrappers.<TicketOrder>lambdaQuery()
                                .in(TicketOrder::getScreeningId, ids)
                                .orderByDesc(TicketOrder::getId))
                .stream()
                .map(order -> {
                    List<OrderItem> items = orderItemMapper.selectList(
                            Wrappers.<OrderItem>lambdaQuery().eq(OrderItem::getOrderId, order.id()));
                    return new AdminOrderView(order.orderNo(), order.screeningId(), order.status(),
                            order.totalAmount(), order.contactName(),
                            items.stream().map(OrderItem::getSeatLabel).toList(),
                            order.paidAt() == null ? null : order.paidAt().toString());
                }).toList();
    }

    @Transactional
    public void assertCinemaAccess(long cinemaId, long screeningId) {
        Screening screening = screeningMapper.selectById(screeningId);
        if (screening == null || !screening.cinemaId().equals(cinemaId)) {
            throw BusinessException.forbidden("CINEMA_SCOPE_DENIED", "无权访问该影院数据");
        }
    }

    private boolean isPlatformAdmin() {
        var authentication = org.springframework.security.core.context.SecurityContextHolder
                .getContext().getAuthentication();
        return authentication != null && authentication.getAuthorities().stream()
                .anyMatch(a -> "ROLE_PLATFORM_ADMIN".equals(a.getAuthority()));
    }

    public record Dashboard(
            long cinemaId,
            String date,
            long screeningCount,
            long soldSeatCount,
            long revenueAmount) {
    }

    public record AdminOrderView(
            String orderNo,
            long screeningId,
            String status,
            int totalAmount,
            String contactName,
            List<String> seats,
            String paidAt) {
    }
}

