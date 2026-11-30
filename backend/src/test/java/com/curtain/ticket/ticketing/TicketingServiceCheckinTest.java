package com.curtain.ticket.ticketing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.curtain.ticket.admin.CinemaAdminMapper;
import com.curtain.ticket.booking.OrderItemMapper;
import com.curtain.ticket.booking.TicketOrderMapper;
import com.curtain.ticket.catalog.Cinema;
import com.curtain.ticket.catalog.CinemaMapper;
import com.curtain.ticket.catalog.MovieMapper;
import com.curtain.ticket.common.api.BusinessException;
import com.curtain.ticket.scheduling.Screening;
import com.curtain.ticket.scheduling.ScreeningMapper;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;

class TicketingServiceCheckinTest {

    private final TicketMapper ticketMapper = mock(TicketMapper.class);
    private final CheckinMapper checkinMapper = mock(CheckinMapper.class);
    private final ScreeningMapper screeningMapper = mock(ScreeningMapper.class);
    private final CinemaMapper cinemaMapper = mock(CinemaMapper.class);
    private final CinemaAdminMapper cinemaAdminMapper = mock(CinemaAdminMapper.class);
    private final TicketOrderMapper orderMapper = mock(TicketOrderMapper.class);
    private final TicketingService service = new TicketingService(
            ticketMapper,
            checkinMapper,
            screeningMapper,
            cinemaMapper,
            cinemaAdminMapper,
            mock(OrderItemMapper.class),
            mock(MovieMapper.class),
            orderMapper);

    @Test
    void orderCheckinRejectsAOperatorWhoCannotAccessTheCinema() {
        when(cinemaMapper.selectById(9L)).thenReturn(activeCinema(9L));
        when(cinemaAdminMapper.countForUserAndCinema(42L, 9L)).thenReturn(0);

        assertThatThrownBy(() -> service.checkinOrder(42L, "T-ORDER", 9L))
                .isInstanceOfSatisfying(BusinessException.class,
                        error -> assertThat(error.code()).isEqualTo("CINEMA_SCOPE_DENIED"));

        verify(ticketMapper, never()).findIssuedByOrderNo(any());
    }

    @Test
    void orderCheckinDoesNotTouchTheDatabaseWhenTicketsAreAlreadyUsed() {
        when(cinemaMapper.selectById(9L)).thenReturn(activeCinema(9L));
        when(cinemaAdminMapper.countForUserAndCinema(42L, 9L)).thenReturn(1);
        when(ticketMapper.findIssuedByOrderNo("T-USED")).thenReturn(List.of());
        when(ticketMapper.findAnyByOrderNo("T-USED")).thenReturn(List.of(
                new Ticket(1L, 1L, 3L, 7L, "TK-1", "12345678",
                        "USED", LocalDateTime.now(), LocalDateTime.now())));

        assertThatThrownBy(() -> service.checkinOrder(42L, "T-USED", 9L))
                .isInstanceOfSatisfying(BusinessException.class,
                        error -> assertThat(error.code()).isEqualTo("TICKETS_NOT_CHECKINNABLE"));

        verify(checkinMapper, never()).insert(any(Checkin.class));
    }

    @Test
    void orderCheckinRejectsACrossCinemaTicketBeforeUpdatingIt() {
        when(cinemaMapper.selectById(9L)).thenReturn(activeCinema(9L));
        when(cinemaAdminMapper.countForUserAndCinema(42L, 9L)).thenReturn(1);
        when(ticketMapper.findIssuedByOrderNo("T-OTHER")).thenReturn(List.of(
                new Ticket(1L, 1L, 3L, 7L, "TK-1", "12345678",
                        "ISSUED", LocalDateTime.now(), null)));
        when(screeningMapper.selectById(3L)).thenReturn(screening(3L, 10L));

        assertThatThrownBy(() -> service.checkinOrder(42L, "T-OTHER", 9L))
                .isInstanceOfSatisfying(BusinessException.class,
                        error -> assertThat(error.code()).isEqualTo("WRONG_CINEMA"));

        verify(ticketMapper, never()).markUsed(anyLong(), any());
    }

    @Test
    void repeatTicketCheckinIsRejectedByTheConditionalUpdate() {
        when(cinemaMapper.selectById(9L)).thenReturn(activeCinema(9L));
        when(cinemaAdminMapper.countForUserAndCinema(42L, 9L)).thenReturn(1);
        when(ticketMapper.selectOne(any())).thenReturn(
                new Ticket(1L, 1L, 3L, 7L, "TK-1", "12345678",
                        "ISSUED", LocalDateTime.now(), null));
        when(screeningMapper.selectById(3L)).thenReturn(screening(3L, 9L));
        when(ticketMapper.markUsed(eq(1L), any())).thenReturn(0);

        assertThatThrownBy(() -> service.checkin(42L, "12345678", 9L))
                .isInstanceOfSatisfying(BusinessException.class,
                        error -> assertThat(error.code()).isEqualTo("TICKET_ALREADY_USED"));

        verify(checkinMapper, never()).insert(any(Checkin.class));
    }

    @Test
    void orderCheckinMarksEveryIssuedTicketAndWritesOneAuditRowPerTicket() {
        when(cinemaMapper.selectById(9L)).thenReturn(activeCinema(9L));
        when(cinemaAdminMapper.countForUserAndCinema(42L, 9L)).thenReturn(1);
        when(ticketMapper.findIssuedByOrderNo("T-READY")).thenReturn(List.of(
                new Ticket(1L, 1L, 3L, 7L, "TK-1", "12345678",
                        "ISSUED", LocalDateTime.now(), null),
                new Ticket(2L, 2L, 3L, 7L, "TK-2", "12345679",
                        "ISSUED", LocalDateTime.now(), null)));
        when(screeningMapper.selectById(3L)).thenReturn(screening(3L, 9L));
        when(ticketMapper.markUsed(anyLong(), any())).thenReturn(1);
        when(ticketMapper.findOrderIdForTicket(anyLong())).thenReturn(77L);
        when(ticketMapper.countUnusedForOrder(77L)).thenReturn(0L);

        var result = service.checkinOrder(42L, "T-READY", 9L);

        assertThat(result.status()).isEqualTo("USED");
        verify(ticketMapper).markUsed(eq(1L), any());
        verify(ticketMapper).markUsed(eq(2L), any());
        verify(checkinMapper, org.mockito.Mockito.times(2)).insert(any(Checkin.class));
        verify(orderMapper).markUsed(77L);
    }

    @Test
    void keepsOrderInTicketIssuedWhenAnotherSeatStillNeedsCheckin() {
        when(cinemaMapper.selectById(9L)).thenReturn(activeCinema(9L));
        when(cinemaAdminMapper.countForUserAndCinema(42L, 9L)).thenReturn(1);
        when(ticketMapper.selectOne(any())).thenReturn(
                new Ticket(1L, 1L, 3L, 7L, "TK-1", "12345678",
                        "ISSUED", LocalDateTime.now(), null));
        when(screeningMapper.selectById(3L)).thenReturn(screening(3L, 9L));
        when(ticketMapper.markUsed(eq(1L), any())).thenReturn(1);
        when(ticketMapper.findOrderIdForTicket(1L)).thenReturn(77L);
        when(ticketMapper.countUnusedForOrder(77L)).thenReturn(1L);

        service.checkin(42L, "12345678", 9L);

        verify(orderMapper, never()).markUsed(77L);
    }

    private Cinema activeCinema(long id) {
        return new Cinema(id, "310000", "测试影院", "测试地址",
                null, null, null, "ACTIVE");
    }

    private Screening screening(long id, long cinemaId) {
        return new Screening(id, 1L, cinemaId, 1L,
                LocalDateTime.now().plusHours(1), LocalDateTime.now().plusHours(3),
                "国语", "2D", 4600, "ON_SALE");
    }
}
