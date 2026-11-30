package com.curtain.ticket.payment;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.curtain.ticket.booking.OrderItem;
import com.curtain.ticket.booking.OrderItemMapper;
import com.curtain.ticket.booking.TicketOrder;
import com.curtain.ticket.booking.TicketOrderMapper;
import com.curtain.ticket.common.api.BusinessException;
import com.curtain.ticket.config.AppProperties;
import com.curtain.ticket.coupon.CouponService;
import com.curtain.ticket.scheduling.ScreeningSeatMapper;
import com.curtain.ticket.ticketing.Ticket;
import com.curtain.ticket.ticketing.TicketMapper;
import java.time.LocalDateTime;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.util.List;
import java.util.UUID;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PaymentService {

    private final TicketOrderMapper orderMapper;
    private final OrderItemMapper orderItemMapper;
    private final PaymentMapper paymentMapper;
    private final TicketMapper ticketMapper;
    private final ScreeningSeatMapper seatMapper;
    private final AppProperties properties;
    private final CouponService couponService;

    public PaymentService(
            TicketOrderMapper orderMapper,
            OrderItemMapper orderItemMapper,
            PaymentMapper paymentMapper,
            TicketMapper ticketMapper,
            ScreeningSeatMapper seatMapper,
            AppProperties properties,
            CouponService couponService) {
        this.orderMapper = orderMapper;
        this.orderItemMapper = orderItemMapper;
        this.paymentMapper = paymentMapper;
        this.ticketMapper = ticketMapper;
        this.seatMapper = seatMapper;
        this.properties = properties;
        this.couponService = couponService;
    }

    @Transactional
    public PaymentView pay(long userId, String orderNo) {
        TicketOrder order = orderMapper.selectOne(
                Wrappers.<TicketOrder>lambdaQuery()
                        .eq(TicketOrder::getOrderNo, orderNo)
                        .eq(TicketOrder::getUserId, userId));
        if (order == null) {
            throw BusinessException.notFound("ORDER_NOT_FOUND", "订单不存在");
        }
        if (!"PENDING_PAYMENT".equals(order.status())) {
            throw BusinessException.conflict("ORDER_NOT_PAYABLE", "订单当前不可支付");
        }
        if (order.expiresAt().isBefore(LocalDateTime.now())) {
            throw BusinessException.conflict("ORDER_EXPIRED", "订单已过期");
        }

        String tradeNo = "MOCK_" + UUID.randomUUID().toString().replace("-", "");
        Payment payment = new Payment(
                null, order.id(), "MOCK", tradeNo, order.totalAmount(), "SUCCESS", LocalDateTime.now());
        paymentMapper.insert(payment);
        completePayment(order, tradeNo);
        return new PaymentView(tradeNo, "SUCCESS", ticketsFor(order));
    }

    @Transactional
    public PaymentView callback(String orderNo, String providerTradeNo, int amount, String signature) {
        String expected = sign(orderNo + "|" + providerTradeNo + "|" + amount);
        if (!MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8),
                signature.getBytes(StandardCharsets.UTF_8))) {
            throw BusinessException.badRequest("INVALID_SIGNATURE", "支付回调签名无效");
        }
        TicketOrder order = orderMapper.selectOne(
                Wrappers.<TicketOrder>lambdaQuery().eq(TicketOrder::getOrderNo, orderNo));
        if (order == null) {
            throw BusinessException.notFound("ORDER_NOT_FOUND", "订单不存在");
        }
        if (order.totalAmount() != amount) {
            throw BusinessException.badRequest("PAYMENT_AMOUNT_MISMATCH", "支付金额与订单不一致");
        }
        Payment existing = paymentMapper.selectOne(
                Wrappers.<Payment>lambdaQuery().eq(Payment::getProviderTradeNo, providerTradeNo));
        if (existing != null) {
            return new PaymentView(providerTradeNo, "SUCCESS", ticketsFor(order));
        }
        if ("PAID".equals(order.status()) || "TICKET_ISSUED".equals(order.status())
                || "USED".equals(order.status())) {
            return new PaymentView(providerTradeNo, "SUCCESS", ticketsFor(order));
        }
        try {
            Payment payment = new Payment();
            payment.setOrderId(order.id());
            payment.setProvider("MOCK");
            payment.setProviderTradeNo(providerTradeNo);
            payment.setAmount(amount);
            payment.setStatus("SUCCESS");
            payment.setPaidAt(LocalDateTime.now());
            paymentMapper.insert(payment);
        } catch (DuplicateKeyException ignored) {
            return new PaymentView(providerTradeNo, "SUCCESS", ticketsFor(order));
        }
        completePayment(order, providerTradeNo);
        return new PaymentView(providerTradeNo, "SUCCESS", ticketsFor(order));
    }

    public String sign(String payload) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            String secret = properties.payment().callbackSecret();
            if (secret == null || secret.isBlank()) {
                throw new IllegalStateException("PAYMENT_CALLBACK_SECRET is not configured");
            }
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return java.util.HexFormat.of().formatHex(mac.doFinal(payload.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception ex) {
            throw new IllegalStateException("Unable to sign callback", ex);
        }
    }

    private void completePayment(TicketOrder order, String tradeNo) {
        int paid = orderMapper.markPaid(order.id(), LocalDateTime.now());
        if (paid == 0) {
            TicketOrder current = orderMapper.selectById(order.id());
            if (current != null && ("PAID".equals(current.status())
                    || "TICKET_ISSUED".equals(current.status())
                    || "USED".equals(current.status()))) {
                return;
            }
            throw BusinessException.conflict("ORDER_NOT_PAYABLE", "订单状态已变化");
        }
        couponService.markUsed(order.userId(), order.couponClaimId());
        List<OrderItem> items = orderItemMapper.selectList(
                Wrappers.<OrderItem>lambdaQuery().eq(OrderItem::getOrderId, order.id()));
        if (items.isEmpty()) {
            throw BusinessException.conflict("ORDER_HAS_NO_ITEMS", "订单缺少座位明细，无法出票");
        }
        for (OrderItem item : items) {
            Ticket existing = ticketMapper.selectOne(
                    Wrappers.<Ticket>lambdaQuery().eq(Ticket::getOrderItemId, item.id()));
            if (existing == null) {
                insertTicket(item, order);
            }
        }
        var seatIds = items.stream().map(OrderItem::getScreeningSeatId).toList();
        if (!seatIds.isEmpty()) {
            seatMapper.markSoldBySeatIds(order.screeningId(), seatIds);
        }
        orderMapper.markTicketIssued(order.id());
    }

    private void insertTicket(OrderItem item, TicketOrder order) {
        // Pickup codes are globally unique. A collision is rare but must not turn
        // a successful payment into a failed request while the transaction is open.
        for (int attempt = 0; attempt < 3; attempt++) {
            try {
                ticketMapper.insert(new Ticket(null, item.id(), order.screeningId(), order.userId(),
                        "TK" + UUID.randomUUID().toString().replace("-", "").substring(0, 20).toUpperCase(),
                        String.format("%08d",
                                Math.floorMod(UUID.randomUUID().getMostSignificantBits(), 100_000_000)),
                        "ISSUED", LocalDateTime.now(), null));
                return;
            } catch (DuplicateKeyException ex) {
                if (attempt == 2) {
                    throw ex;
                }
            }
        }
    }

    private List<Ticket> ticketsFor(TicketOrder order) {
        List<Long> itemIds = orderItemMapper.selectList(
                        Wrappers.<OrderItem>lambdaQuery().eq(OrderItem::getOrderId, order.id()))
                .stream().map(OrderItem::id).toList();
        if (itemIds.isEmpty()) {
            return List.of();
        }
        return ticketMapper.selectList(
                Wrappers.<Ticket>lambdaQuery().in(Ticket::getOrderItemId, itemIds));
    }

    public record PaymentView(String providerTradeNo, String status, List<Ticket> tickets) {
    }
}

