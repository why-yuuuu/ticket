package com.curtain.ticket.review;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.curtain.ticket.catalog.CinemaMapper;
import com.curtain.ticket.catalog.MovieMapper;
import com.curtain.ticket.common.api.BusinessException;
import com.curtain.ticket.scheduling.ScreeningMapper;
import com.curtain.ticket.ticketing.Ticket;
import com.curtain.ticket.ticketing.TicketMapper;
import org.junit.jupiter.api.Test;

class ReviewServiceValidationTest {

    @Test
    void rejectsAReviewBeforeTheTicketIsCheckedIn() {
        MovieReviewMapper reviewMapper = mock(MovieReviewMapper.class);
        TicketMapper ticketMapper = mock(TicketMapper.class);
        ReviewService service = new ReviewService(reviewMapper, ticketMapper,
                mock(ScreeningMapper.class), mock(MovieMapper.class), mock(CinemaMapper.class));
        Ticket ticket = new Ticket();
        ticket.setTicketNo("TK-NOT-USED");
        ticket.setUserId(7L);
        ticket.setStatus("ISSUED");
        when(ticketMapper.selectOne(any())).thenReturn(ticket);

        assertThatThrownBy(() -> service.create(7L, "TK-NOT-USED", 5, "看完想说两句"))
                .isInstanceOf(BusinessException.class)
                .extracting(ex -> ((BusinessException) ex).code())
                .isEqualTo("TICKET_NOT_USED");
    }

    @Test
    void rejectsInvalidRatingsEvenForASettledTicket() {
        MovieReviewMapper reviewMapper = mock(MovieReviewMapper.class);
        TicketMapper ticketMapper = mock(TicketMapper.class);
        ReviewService service = new ReviewService(reviewMapper, ticketMapper,
                mock(ScreeningMapper.class), mock(MovieMapper.class), mock(CinemaMapper.class));
        Ticket ticket = new Ticket();
        ticket.setTicketNo("TK-USED");
        ticket.setUserId(7L);
        ticket.setStatus("USED");
        when(ticketMapper.selectOne(any())).thenReturn(ticket);

        assertThatThrownBy(() -> service.create(7L, "TK-USED", 0, "评分必须合法"))
                .isInstanceOf(BusinessException.class)
                .extracting(ex -> ((BusinessException) ex).code())
                .isEqualTo("INVALID_RATING");
    }
}
