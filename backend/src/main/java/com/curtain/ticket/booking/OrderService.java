package com.curtain.ticket.booking;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.curtain.ticket.common.api.BusinessException;
import com.curtain.ticket.scheduling.Screening;
import com.curtain.ticket.scheduling.ScreeningSeat;
import com.curtain.ticket.scheduling.ScreeningSeatMapper;
import com.curtain.ticket.scheduling.ScreeningService;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OrderService {

    private final TicketOrderMapper orderMapper;
    private final OrderItemMapper orderItemMapper;
    private final ScreeningSeatMapper seatMapper;
    private final ScreeningService screeningService;
    private final SeatHoldService seatHoldService;

    public OrderService(
            TicketOrderMapper orderMapper,
            OrderItemMapper orderItemMapper,
            ScreeningSeatMapper seatMapper,
            ScreeningService screeningService,
            SeatHoldService seatHoldService) {
        this.orderMapper = orderMapper;
        this.orderItemMapper = orderItemMapper;
        this.seatMapper = seatMapper;
        this.screeningService = screeningService;
        this.seatHoldService = seatHoldService;
    }

    @Transactional
    public OrderView create(
            long userId,
            String holdToken,
            String contactName,
            String contactPhone,
            String idempotencyKey) {
        TicketOrder previous = orderMapper.selectOne(
                Wrappers.<TicketOrder>lambdaQuery()
                        .eq(TicketOrder::getUserId, userId)
                        .eq(TicketOrder::getIdempotencyKey, idempotencyKey));
        if (previous != null) {
            return view(previous);
        }

        SeatHold hold = seatHoldService.requireActiveHold(userId, holdToken);
        Screening screening = screeningService.require(hold.screeningId());
        if (!"ON_SALE".equals(screening.status())) {
            throw BusinessException.conflict("SCREENING_NOT_ON_SALE", "该场次当前不可售");
        }

        List<SeatHold> heldSeats = seatHoldMapperList(holdToken);
        List<ScreeningSeat> seats = seatMapper.selectList(
                Wrappers.<ScreeningSeat>lambdaQuery()
                        .in(ScreeningSeat::getId,
                                heldSeats.stream().map(SeatHold::getScreeningSeatId).toList())
                        .eq(ScreeningSeat::getScreeningId, hold.screeningId()));
        if (seats.size() != heldSeats.size()
                || seats.stream().anyMatch(seat -> !holdToken.equals(seat.holdToken()))) {
            throw BusinessException.conflict("HOLD_INVALID", "占座状态已变化，请重新选座");
        }

        int total = seats.stream().mapToInt(ScreeningSeat::getPrice).sum();
        TicketOrder order = new TicketOrder(
                null,
                orderNo(),
                userId,
                hold.screeningId(),
                "PENDING_PAYMENT",
                total,
                contactName,
                contactPhone,
                idempotencyKey,
                hold.expiresAt(),
                null,
                null);
        try {
            orderMapper.insert(order);
        } catch (DuplicateKeyException ex) {
            return view(orderMapper.selectOne(
                    Wrappers.<TicketOrder>lambdaQuery()
                            .eq(TicketOrder::getUserId, userId)
                            .eq(TicketOrder::getIdempotencyKey, idempotencyKey)));
        }
        for (ScreeningSeat seat : seats) {
            orderItemMapper.insert(new OrderItem(
                    null, order.id(), seat.id(), seat.seatLabel(), seat.price()));
        }
        return view(order);
    }

    @Transactional(readOnly = true)
    public OrderView findForUser(long userId, String orderNo) {
        TicketOrder order = orderMapper.selectOne(
                Wrappers.<TicketOrder>lambdaQuery()
                        .eq(TicketOrder::getOrderNo, orderNo)
                        .eq(TicketOrder::getUserId, userId));
        if (order == null) {
            throw BusinessException.notFound("ORDER_NOT_FOUND", "订单不存在");
        }
        return view(order);
    }

    @Transactional(readOnly = true)
    public List<OrderView> listForUser(long userId) {
        return orderMapper.selectList(
                        Wrappers.<TicketOrder>lambdaQuery()
                                .eq(TicketOrder::getUserId, userId)
                                .orderByDesc(TicketOrder::getId))
                .stream().map(this::view).toList();
    }

    @Transactional
    public void cancel(long userId, String orderNo) {
        TicketOrder order = orderMapper.selectOne(
                Wrappers.<TicketOrder>lambdaQuery()
                        .eq(TicketOrder::getOrderNo, orderNo)
                        .eq(TicketOrder::getUserId, userId));
        if (order == null) {
            throw BusinessException.notFound("ORDER_NOT_FOUND", "订单不存在");
        }
        int updated = orderMapper.close(order.id(), LocalDateTime.now());
        if (updated != 1) {
            throw BusinessException.conflict("ORDER_NOT_CANCELLABLE", "只有待支付订单可以取消");
        }
        releaseSeatsForOrder(order);
    }

    @Transactional
    public void closeExpired(TicketOrder order) {
        if (orderMapper.close(order.id(), LocalDateTime.now()) == 1) {
            releaseSeatsForOrder(order);
        }
    }

    private void releaseSeatsForOrder(TicketOrder order) {
        List<OrderItem> items = orderItemMapper.selectList(
                Wrappers.<OrderItem>lambdaQuery().eq(OrderItem::getOrderId, order.id()));
        for (OrderItem item : items) {
            ScreeningSeat seat = seatMapper.selectById(item.screeningSeatId());
            if (seat != null && seat.holdToken() != null) {
                seatMapper.releaseHold(order.screeningId(), seat.holdToken());
            }
        }
    }

    private List<SeatHold> seatHoldMapperList(String token) {
        return seatHoldService.listByToken(token);
    }

    private OrderView view(TicketOrder order) {
        List<OrderItem> items = orderItemMapper.selectList(
                Wrappers.<OrderItem>lambdaQuery().eq(OrderItem::getOrderId, order.id()));
        return new OrderView(order.orderNo(), order.screeningId(), order.status(), order.totalAmount(),
                order.expiresAt().toString(), order.contactName(), order.contactPhone(),
                items.stream().map(i -> new ItemView(i.seatLabel(), i.unitPrice())).toList());
    }

    private String orderNo() {
        return "T" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyMMddHHmmss"))
                + UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase();
    }

    public record OrderView(
            String orderNo,
            Long screeningId,
            String status,
            Integer totalAmount,
            String expiresAt,
            String contactName,
            String contactPhone,
            List<ItemView> items) {
    }

    public record ItemView(String seatLabel, Integer unitPrice) {
    }
}

