package com.curtain.ticket.booking;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.curtain.ticket.common.api.BusinessException;
import com.curtain.ticket.coupon.CouponService;
import com.curtain.ticket.scheduling.ScreeningSeatMapper;
import com.curtain.ticket.scheduling.ScreeningService;
import com.curtain.ticket.ticketing.Ticket;
import com.curtain.ticket.ticketing.TicketMapper;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;

class OrderRefundTest {

    private final TicketOrderMapper orderMapper = org.mockito.Mockito.mock(TicketOrderMapper.class);
    private final OrderItemMapper orderItemMapper = org.mockito.Mockito.mock(OrderItemMapper.class);
    private final ScreeningSeatMapper seatMapper = org.mockito.Mockito.mock(ScreeningSeatMapper.class);
    private final CouponService couponService = org.mockito.Mockito.mock(CouponService.class);
    private final TicketMapper ticketMapper = org.mockito.Mockito.mock(TicketMapper.class);
    private final OrderService service = new OrderService(
            orderMapper,
            orderItemMapper,
            seatMapper,
            org.mockito.Mockito.mock(ScreeningService.class),
            org.mockito.Mockito.mock(SeatHoldService.class),
            couponService,
            ticketMapper);

    @Test
    void refundVoidsIssuedTicketsReleasesSeatsAndRestoresCoupon() {
        TicketOrder order = issuedOrder();
        when(orderMapper.selectOne(any())).thenReturn(order);
        when(ticketMapper.findAnyByOrderNo("T-REFUND")).thenReturn(List.of(
                ticket("ISSUED"), ticket("ISSUED")));
        when(ticketMapper.voidIssuedByOrderNo("T-REFUND")).thenReturn(2);
        when(orderMapper.markRefunded(anyLong(), any())).thenReturn(1);
        when(orderItemMapper.selectList(any())).thenReturn(List.of(
                new OrderItem(1L, 7L, 11L, "A1", 4600),
                new OrderItem(2L, 7L, 12L, "A2", 4600)));
        when(orderMapper.selectById(7L)).thenAnswer(invocation -> {
            order.setStatus("REFUNDED");
            order.setRefundedAt(LocalDateTime.now());
            return order;
        });

        var view = service.refund(5L, "T-REFUND");

        assertThat(view.status()).isEqualTo("REFUNDED");
        verify(ticketMapper).voidIssuedByOrderNo("T-REFUND");
        verify(orderMapper).markRefunded(anyLong(), any());
        verify(seatMapper).releaseSoldBySeatIds(2L, List.of(11L, 12L));
        verify(couponService).restoreAfterRefund(5L, 99L);
    }

    @Test
    void refundRejectsAnOrderWithAnyUsedTicketBeforeChangingAnything() {
        when(orderMapper.selectOne(any())).thenReturn(issuedOrder());
        when(ticketMapper.findAnyByOrderNo("T-REFUND")).thenReturn(List.of(
                ticket("ISSUED"), ticket("USED")));

        assertThatThrownBy(() -> service.refund(5L, "T-REFUND"))
                .isInstanceOfSatisfying(BusinessException.class,
                        error -> assertThat(error.code()).isEqualTo("TICKET_ALREADY_USED"));

        verify(ticketMapper, never()).voidIssuedByOrderNo(any());
        verify(orderMapper, never()).markRefunded(anyLong(), any());
        verify(couponService, never()).restoreAfterRefund(anyLong(), any());
    }

    @Test
    void repeatedRefundReturnsTheExistingRefundedOrder() {
        TicketOrder order = issuedOrder();
        order.setStatus("REFUNDED");
        when(orderMapper.selectOne(any())).thenReturn(order);

        var view = service.refund(5L, "T-REFUND");

        assertThat(view.status()).isEqualTo("REFUNDED");
        verify(ticketMapper, never()).findAnyByOrderNo(any());
        verify(seatMapper, never()).releaseSoldBySeatIds(anyLong(), any());
    }

    private TicketOrder issuedOrder() {
        return new TicketOrder(
                7L, "T-REFUND", 5L, 2L, 9200, 500, 99L,
                "TICKET_ISSUED", 8700, "观众", "13912345678",
                "idem-refund", LocalDateTime.now().plusMinutes(5),
                LocalDateTime.now(), null, null, LocalDateTime.now());
    }

    private Ticket ticket(String status) {
        return new Ticket(null, null, 2L, 5L, "TK-" + status, "12345678",
                status, LocalDateTime.now(), null);
    }
}
