package com.curtain.ticket.admin;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.curtain.ticket.booking.OrderItemMapper;
import com.curtain.ticket.booking.TicketOrder;
import com.curtain.ticket.booking.TicketOrderMapper;
import com.curtain.ticket.catalog.CinemaMapper;
import com.curtain.ticket.catalog.Movie;
import com.curtain.ticket.catalog.MovieMapper;
import com.curtain.ticket.common.api.BusinessException;
import com.curtain.ticket.scheduling.Screening;
import com.curtain.ticket.scheduling.ScreeningMapper;
import com.curtain.ticket.scheduling.ScreeningSeatMapper;
import com.curtain.ticket.security.CurrentUser;
import com.curtain.ticket.ticketing.TicketMapper;
import com.curtain.ticket.review.MovieReviewMapper;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

class AdminServiceScopeTest {

    private final ScreeningMapper screeningMapper = mock(ScreeningMapper.class);
    private final ScreeningSeatMapper seatMapper = mock(ScreeningSeatMapper.class);
    private final TicketOrderMapper orderMapper = mock(TicketOrderMapper.class);
    private final OrderItemMapper orderItemMapper = mock(OrderItemMapper.class);
    private final CinemaAdminMapper cinemaAdminMapper = mock(CinemaAdminMapper.class);
    private final AdminScreeningMapper adminScreeningMapper = mock(AdminScreeningMapper.class);
    private final AdminSeatMapper adminSeatMapper = mock(AdminSeatMapper.class);
    private final TicketMapper ticketMapper = mock(TicketMapper.class);
    private final MovieMapper movieMapper = mock(MovieMapper.class);
    private final CinemaMapper cinemaMapper = mock(CinemaMapper.class);
    private final AdminService service = new AdminService(
            screeningMapper,
            seatMapper,
            orderMapper,
            orderItemMapper,
            cinemaAdminMapper,
            movieMapper,
            ticketMapper,
            cinemaMapper,
            adminScreeningMapper,
            adminSeatMapper,
            mock(MovieReviewMapper.class));

    @AfterEach
    void clearAuthentication() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void screeningCreationFailsBeforeWritingWhenCinemaIsOutsideOperatorScope() {
        authenticateAs(42L);
        when(cinemaAdminMapper.countForUserAndCinema(42L, 9L)).thenReturn(0);

        assertThatThrownBy(() -> service.createScreening(
                9L, 1L, 1L, LocalDateTime.now().plusDays(1), 4600, "国语", "2D"))
                .isInstanceOfSatisfying(BusinessException.class,
                        error -> org.assertj.core.api.Assertions.assertThat(error.code())
                                .isEqualTo("CINEMA_SCOPE_DENIED"));

        verifyNoInteractions(screeningMapper, adminSeatMapper, adminScreeningMapper);
    }

    @Test
    void hallListIsProtectedEvenWhenCinemaExists() {
        authenticateAs(42L);
        when(cinemaAdminMapper.countForUserAndCinema(42L, 9L)).thenReturn(0);

        assertThatThrownBy(() -> service.halls(9L))
                .isInstanceOfSatisfying(BusinessException.class,
                        error -> org.assertj.core.api.Assertions.assertThat(error.code())
                                .isEqualTo("CINEMA_SCOPE_DENIED"));

        verify(cinemaAdminMapper, never()).findHalls(org.mockito.ArgumentMatchers.anyLong());
    }

    @Test
    void dashboardRevenueUsesOrderTotalAfterDiscount() {
        authenticateAs(42L);
        LocalDate date = LocalDate.now();
        LocalDateTime startsAt = date.atTime(10, 0);
        when(cinemaAdminMapper.countForUserAndCinema(42L, 9L)).thenReturn(1);
        when(screeningMapper.selectList(org.mockito.ArgumentMatchers.any()))
                .thenReturn(List.of(new Screening(
                        3L, 1L, 9L, 1L, startsAt, startsAt.plusHours(2),
                        "国语", "2D", 4600, "ON_SALE")));
        when(seatMapper.selectList(org.mockito.ArgumentMatchers.any()))
                .thenReturn(new ArrayList<>());
        when(orderMapper.selectList(org.mockito.ArgumentMatchers.any())).thenReturn(List.of(
                new TicketOrder(1L, "T-PAID", 7L, 3L, 9280, 1200, 1L,
                        "TICKET_ISSUED", 8080, "测试观众", "13912345678",
                        "idem-1", startsAt.plusMinutes(10), startsAt, null, null, startsAt),
                new TicketOrder(2L, "T-PENDING", 8L, 3L, 4600, 0, null,
                        "PENDING_PAYMENT", 4600, "待支付观众", "13912345679",
                        "idem-2", startsAt.plusMinutes(10), null, null, null, startsAt)));
        when(ticketMapper.selectCount(org.mockito.ArgumentMatchers.any())).thenReturn(2L);

        var dashboard = service.dashboard(9L, date);

        assertThat(dashboard.revenueAmount()).isEqualTo(8080);
        assertThat(dashboard.metrics().pendingPaymentCount()).isEqualTo(1);
        assertThat(dashboard.metrics().pendingPickupCount()).isEqualTo(2);
    }

    @Test
    void orderDetailRefusesAnOrderFromAnotherCinemaEvenWithAValidOrderNumber() {
        authenticateAs(42L);
        LocalDateTime startsAt = LocalDateTime.now().plusHours(1);
        when(cinemaAdminMapper.countForUserAndCinema(42L, 9L)).thenReturn(1);
        when(orderMapper.selectOne(org.mockito.ArgumentMatchers.any()))
                .thenReturn(new TicketOrder(1L, "T-CROSS", 7L, 3L, 4600, 0, null,
                        "TICKET_ISSUED", 4600, "测试观众", "13912345678",
                        "idem-1", startsAt.plusMinutes(10), startsAt, null, null, startsAt));
        when(screeningMapper.selectById(3L))
                .thenReturn(new Screening(3L, 1L, 10L, 1L, startsAt, startsAt.plusHours(2),
                        "国语", "2D", 4600, "ON_SALE"));

        assertThatThrownBy(() -> service.order(9L, "T-CROSS"))
                .isInstanceOfSatisfying(BusinessException.class,
                        error -> assertThat(error.code()).isEqualTo("CINEMA_SCOPE_DENIED"));
    }

    @Test
    void screeningWithSoldSeatsCannotBeEdited() {
        authenticateAs(42L);
        LocalDateTime startsAt = LocalDateTime.now().plusHours(2);
        when(cinemaAdminMapper.countForUserAndCinema(42L, 9L)).thenReturn(1);
        when(screeningMapper.selectById(3L))
                .thenReturn(new Screening(3L, 1L, 9L, 1L, startsAt, startsAt.plusHours(2),
                        "国语", "2D", 4600, "ON_SALE"));
        when(seatMapper.selectCount(org.mockito.ArgumentMatchers.any())).thenReturn(1L);

        assertThatThrownBy(() -> service.updateScreening(
                9L, 3L, 1L, 1L, startsAt.plusHours(1), 5000, "英语", "IMAX"))
                .isInstanceOfSatisfying(BusinessException.class,
                        error -> assertThat(error.code()).isEqualTo("SCREENING_ALREADY_STARTED"));

        verify(screeningMapper, never()).updateById(
                org.mockito.ArgumentMatchers.any(Screening.class));
    }

    @Test
    void hallLayoutCannotChangeAfterSeatSnapshotsExist() {
        authenticateAs(42L);
        when(cinemaAdminMapper.countForUserAndCinema(42L, 9L)).thenReturn(1);
        when(cinemaAdminMapper.findHalls(9L)).thenReturn(List.of(
                new HallRow(5L, 9L, "1 号厅", 8, 12, "STANDARD")));
        when(cinemaAdminMapper.countHallSnapshots(5L)).thenReturn(3L);

        assertThatThrownBy(() -> service.updateHall(
                9L, 5L, "1 号厅", 10, 12, "STANDARD"))
                .isInstanceOfSatisfying(BusinessException.class,
                        error -> assertThat(error.code()).isEqualTo("HALL_LAYOUT_IN_USE"));

        verify(cinemaAdminMapper, never()).updateHall(
                org.mockito.ArgumentMatchers.anyLong(),
                org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.anyInt(),
                org.mockito.ArgumentMatchers.anyInt(),
                org.mockito.ArgumentMatchers.anyString());
    }

    @Test
    void offlineMovieCannotBeScheduled() {
        authenticateAs(42L);
        LocalDateTime startsAt = LocalDateTime.now().plusDays(1);
        when(cinemaAdminMapper.countForUserAndCinema(42L, 9L)).thenReturn(1);
        when(cinemaMapper.selectById(9L)).thenReturn(new com.curtain.ticket.catalog.Cinema(
                9L, "310000", "测试影院", "测试地址", null, null, null, "ACTIVE"));
        Movie offlineMovie = new Movie();
        offlineMovie.setId(1L);
        offlineMovie.setTitle("已下架影片");
        offlineMovie.setOriginalTitle("Offline");
        offlineMovie.setSynopsis("简介");
        offlineMovie.setDurationMinutes(120);
        offlineMovie.setStatus("OFFLINE");
        when(movieMapper.selectById(1L)).thenReturn(offlineMovie);
        when(cinemaAdminMapper.findHalls(9L)).thenReturn(List.of(
                new HallRow(5L, 9L, "1 号厅", 8, 12, "STANDARD")));

        assertThatThrownBy(() -> service.createScreening(
                9L, 1L, 5L, startsAt, 4600, "国语", "2D"))
                .isInstanceOfSatisfying(BusinessException.class,
                        error -> assertThat(error.code()).isEqualTo("MOVIE_OFFLINE"));

        verifyNoInteractions(adminScreeningMapper);
        verify(screeningMapper, never()).insert(
                org.mockito.ArgumentMatchers.any(Screening.class));
    }

    private void authenticateAs(long userId) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(userId, null, List.of()));
    }
}
