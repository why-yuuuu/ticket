package com.curtain.ticket.booking;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.curtain.ticket.scheduling.ScreeningSeatMapper;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class SeatHoldCleanupJob {

    private final ScreeningSeatMapper seatMapper;
    private final SeatHoldMapper seatHoldMapper;
    private final TicketOrderMapper orderMapper;
    private final OrderService orderService;

    public SeatHoldCleanupJob(
            ScreeningSeatMapper seatMapper,
            SeatHoldMapper seatHoldMapper,
            TicketOrderMapper orderMapper,
            OrderService orderService) {
        this.seatMapper = seatMapper;
        this.seatHoldMapper = seatHoldMapper;
        this.orderMapper = orderMapper;
        this.orderService = orderService;
    }

    @Scheduled(fixedDelayString = "${app.hold.cleanup-interval:30s}")
    @Transactional
    public void releaseExpiredHolds() {
        LocalDateTime now = LocalDateTime.now();
        List<TicketOrder> expired = orderMapper.findExpired(now);
        for (TicketOrder order : expired) {
            orderService.closeExpired(order);
        }
        seatMapper.releaseExpired(now);
        seatHoldMapper.delete(
                Wrappers.<SeatHold>lambdaQuery().lt(SeatHold::getExpiresAt, now));
    }
}

