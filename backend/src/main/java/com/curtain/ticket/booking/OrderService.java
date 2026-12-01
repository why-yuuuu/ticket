package com.curtain.ticket.booking;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.curtain.ticket.common.api.BusinessException;
import com.curtain.ticket.coupon.CouponService;
import com.curtain.ticket.scheduling.Screening;
import com.curtain.ticket.scheduling.ScreeningSeat;
import com.curtain.ticket.scheduling.ScreeningSeatMapper;
import com.curtain.ticket.scheduling.ScreeningService;
import com.curtain.ticket.ticketing.Ticket;
import com.curtain.ticket.ticketing.TicketMapper;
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
    private final CouponService couponService;
    private final TicketMapper ticketMapper;

    public OrderService(
            TicketOrderMapper orderMapper,
            OrderItemMapper orderItemMapper,
            ScreeningSeatMapper seatMapper,
            ScreeningService screeningService,
            SeatHoldService seatHoldService,
            CouponService couponService,
            TicketMapper ticketMapper) {
        this.orderMapper = orderMapper;
        this.orderItemMapper = orderItemMapper;
        this.seatMapper = seatMapper;
        this.screeningService = screeningService;
        this.seatHoldService = seatHoldService;
        this.couponService = couponService;
        this.ticketMapper = ticketMapper;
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
                || seats.stream().anyMatch(seat -> !"HELD".equals(seat.status())
                        || !holdToken.equals(seat.holdToken()))) {
            throw BusinessException.conflict("HOLD_INVALID", "占座状态已变化，请重新选座");
        }

        int originalAmount = seats.stream().mapToInt(ScreeningSeat::getPrice).sum();
        TicketOrder order = new TicketOrder(
                null,
                orderNo(),
                userId,
                hold.screeningId(),
                originalAmount,
                0,
                null,
                "PENDING_PAYMENT",
                originalAmount,
                contactName,
                contactPhone,
                idempotencyKey,
                hold.expiresAt(),
                null,
                null,
                null,
                null);
        try {
            orderMapper.insert(order);
        } catch (DuplicateKeyException ex) {
            TicketOrder duplicate = orderMapper.selectOne(
                    Wrappers.<TicketOrder>lambdaQuery()
                            .eq(TicketOrder::getUserId, userId)
                            .eq(TicketOrder::getIdempotencyKey, idempotencyKey));
            if (duplicate == null) {
                throw BusinessException.conflict(
                        "ORDER_CONCURRENTLY_CREATED", "订单正在创建，请稍后重试");
            }
            return view(duplicate);
        }
        if (seatHoldService.consume(userId, holdToken) != seats.size()) {
            throw BusinessException.conflict(
                    "HOLD_ALREADY_CONSUMED", "该占座记录已经生成过订单，请重新选座");
        }
        for (ScreeningSeat seat : seats) {
            orderItemMapper.insert(new OrderItem(
                    null, order.id(), seat.id(), seat.seatLabel(), seat.price()));
        }
        int reserved = seatMapper.markSoldFromHold(
                hold.screeningId(), holdToken, seats.stream().map(ScreeningSeat::id).toList());
        if (reserved != seats.size()) {
            throw BusinessException.conflict("HOLD_STATE_CHANGED", "占座状态已变化，请重新选座");
        }
        return view(order);
    }

    @Transactional
    public OrderView updateCoupon(long userId, String orderNo, Long couponClaimId) {
        TicketOrder order = orderMapper.selectOne(
                Wrappers.<TicketOrder>lambdaQuery()
                        .eq(TicketOrder::getOrderNo, orderNo)
                        .eq(TicketOrder::getUserId, userId));
        if (order == null) {
            throw BusinessException.notFound("ORDER_NOT_FOUND", "订单不存在");
        }
        if (!"PENDING_PAYMENT".equals(order.status())) {
            throw BusinessException.conflict("ORDER_NOT_EDITABLE", "只有待支付订单可以调整优惠券");
        }
        if (order.expiresAt().isBefore(LocalDateTime.now())) {
            throw BusinessException.conflict("ORDER_EXPIRED", "订单已过期");
        }

        CouponService.CouponApplication coupon = couponService.lockForOrder(
                userId, couponClaimId, order.screeningId(), order.originalAmount());
        int total = order.originalAmount() - coupon.discountAmount();
        if (orderMapper.updateCoupon(order.id(), userId, coupon.claimId(), coupon.discountAmount(), total) != 1) {
            couponService.release(userId, coupon.claimId());
            throw BusinessException.conflict("ORDER_STATE_CHANGED", "订单状态已变化，请刷新后重试");
        }
        if (!java.util.Objects.equals(order.couponClaimId(), coupon.claimId())) {
            couponService.release(userId, order.couponClaimId());
        }
        return view(orderMapper.selectById(order.id()));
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
        couponService.release(userId, order.couponClaimId());
        releaseSeatsForOrder(order);
    }

    @Transactional
    public void closeExpired(TicketOrder order) {
        if (orderMapper.close(order.id(), LocalDateTime.now()) == 1) {
            couponService.release(order.userId(), order.couponClaimId());
            releaseSeatsForOrder(order);
        }
    }

    @Transactional
    public OrderView refund(long userId, String orderNo) {
        TicketOrder order = orderMapper.selectOne(
                Wrappers.<TicketOrder>lambdaQuery()
                        .eq(TicketOrder::getOrderNo, orderNo)
                        .eq(TicketOrder::getUserId, userId));
        if (order == null) {
            throw BusinessException.notFound("ORDER_NOT_FOUND", "订单不存在");
        }
        if ("REFUNDED".equals(order.status())) {
            return view(order);
        }
        if (!"TICKET_ISSUED".equals(order.status())) {
            throw BusinessException.conflict("ORDER_NOT_REFUNDABLE", "当前订单状态不可退款");
        }
        List<Ticket> tickets = ticketMapper.findAnyByOrderNo(orderNo);
        if (tickets.isEmpty()) {
            throw BusinessException.conflict("ORDER_HAS_NO_TICKETS", "订单没有可退款票券");
        }
        if (tickets.stream().anyMatch(ticket -> !"ISSUED".equals(ticket.status()))) {
            throw BusinessException.conflict(
                    "TICKET_ALREADY_USED", "订单中有票券已取票或核销，不能退款");
        }
        if (ticketMapper.voidIssuedByOrderNo(orderNo) != tickets.size()) {
            throw BusinessException.conflict("TICKET_STATE_CHANGED", "票券状态已变化，请刷新后重试");
        }
        if (orderMapper.markRefunded(order.id(), LocalDateTime.now()) != 1) {
            throw BusinessException.conflict("ORDER_STATE_CHANGED", "订单状态已变化，请刷新后重试");
        }
        releaseSeatsForOrder(order);
        couponService.restoreAfterRefund(userId, order.couponClaimId());
        return view(orderMapper.selectById(order.id()));
    }

    private void releaseSeatsForOrder(TicketOrder order) {
        List<OrderItem> items = orderItemMapper.selectList(
                Wrappers.<OrderItem>lambdaQuery().eq(OrderItem::getOrderId, order.id()));
        List<Long> seatIds = items.stream().map(OrderItem::screeningSeatId).toList();
        if (!seatIds.isEmpty()) {
            seatMapper.releaseSoldBySeatIds(order.screeningId(), seatIds);
        }
    }

    private List<SeatHold> seatHoldMapperList(String token) {
        return seatHoldService.listByToken(token);
    }

    private OrderView view(TicketOrder order) {
        List<OrderItem> items = orderItemMapper.selectList(
                Wrappers.<OrderItem>lambdaQuery().eq(OrderItem::getOrderId, order.id()));
        return new OrderView(order.orderNo(), order.screeningId(), order.status(),
                order.originalAmount(), order.discountAmount(), order.totalAmount(), order.couponClaimId(),
                order.expiresAt().toString(), order.contactName(), order.contactPhone(),
                items.stream().map(i -> new ItemView(i.seatLabel(), i.unitPrice())).toList(),
                order.refundedAt() == null ? null : order.refundedAt().toString());
    }

    private String orderNo() {
        return "T" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyMMddHHmmss"))
                + UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase();
    }

    public record OrderView(
            String orderNo,
            Long screeningId,
            String status,
            Integer originalAmount,
            Integer discountAmount,
            Integer totalAmount,
            Long couponClaimId,
            String expiresAt,
            String contactName,
            String contactPhone,
            List<ItemView> items,
            String refundedAt) {
    }

    public record ItemView(String seatLabel, Integer unitPrice) {
    }
}

