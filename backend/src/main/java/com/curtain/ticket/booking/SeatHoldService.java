package com.curtain.ticket.booking;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.curtain.ticket.common.api.BusinessException;
import com.curtain.ticket.config.AppProperties;
import com.curtain.ticket.scheduling.ScreeningSeat;
import com.curtain.ticket.scheduling.ScreeningSeatMapper;
import com.curtain.ticket.scheduling.ScreeningService;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;
import java.util.UUID;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class SeatHoldService {

    private final ScreeningSeatMapper seatMapper;
    private final ScreeningService screeningService;
    private final SeatHoldMapper seatHoldMapper;
    private final AppProperties properties;
    private final RedissonClient redisson;
    private final TransactionTemplate transactionTemplate;

    public SeatHoldService(
            ScreeningSeatMapper seatMapper,
            ScreeningService screeningService,
            SeatHoldMapper seatHoldMapper,
            AppProperties properties,
            RedissonClient redisson,
            TransactionTemplate transactionTemplate) {
        this.seatMapper = seatMapper;
        this.screeningService = screeningService;
        this.seatHoldMapper = seatHoldMapper;
        this.properties = properties;
        this.redisson = redisson;
        this.transactionTemplate = transactionTemplate;
    }

    public HoldResult hold(long userId, long screeningId, List<Long> requestedSeatIds) {
        if (requestedSeatIds == null || requestedSeatIds.isEmpty()) {
            throw BusinessException.badRequest("NO_SEATS", "请至少选择一个座位");
        }
        if (requestedSeatIds.size() > 8) {
            throw BusinessException.badRequest("TOO_MANY_SEATS", "单笔最多选择 8 个座位");
        }
        List<Long> seatIds = new ArrayList<>(new TreeSet<>(requestedSeatIds));
        if (seatIds.size() != requestedSeatIds.size()) {
            throw BusinessException.badRequest("DUPLICATE_SEATS", "所选座位重复");
        }
        screeningService.require(screeningId);

        List<ScreeningSeat> seats = seatMapper.selectList(
                Wrappers.<ScreeningSeat>lambdaQuery()
                        .eq(ScreeningSeat::getScreeningId, screeningId)
                        .in(ScreeningSeat::getId, seatIds));
        if (seats.size() != seatIds.size()) {
            throw BusinessException.badRequest("INVALID_SEATS", "包含不属于该场次的座位");
        }
        for (ScreeningSeat seat : seats) {
            if (!"AVAILABLE".equals(seat.status())) {
                throw BusinessException.conflict("SEAT_ALREADY_HELD", "座位 " + seat.seatLabel() + " 已被占用");
            }
        }

        String token = "hld_" + UUID.randomUUID().toString().replace("-", "");
        LocalDateTime expiresAt = LocalDateTime.now().plus(properties.hold().ttl());
        String lockKey = "seat-lock:" + screeningId;
        RLock lock = redisson.getLock(lockKey);
        if (!lock.tryLock()) {
            throw BusinessException.conflict("SEAT_BUSY", "当前场次座位繁忙，请稍后重试");
        }
        try {
            return transactionTemplate.execute(status -> {
                for (ScreeningSeat seat : seats) {
                    int updated = seatMapper.markHeld(screeningId, seat.id(), token, expiresAt);
                    if (updated != 1) {
                        status.setRollbackOnly();
                        throw BusinessException.conflict(
                                "SEAT_ALREADY_HELD", "座位 " + seat.seatLabel() + " 已被其他观众占用");
                    }
                }
                for (Long seatId : seatIds) {
                    seatHoldMapper.insert(new SeatHold(
                            null, token, userId, screeningId, seatId, expiresAt, false));
                }
                int total = seats.stream().mapToInt(ScreeningSeat::getPrice).sum();
                return new HoldResult(token, screeningId, seatIds, expiresAt.toString(), total);
            });
        } catch (RuntimeException ex) {
            // If the transaction fails after some updates, this releases any committed partial state.
            releaseInFreshTransaction(screeningId, token);
            throw ex;
        } finally {
            if (lock.isHeldByCurrentThread()) {
                lock.unlock();
            }
        }
    }

    @Transactional(readOnly = true)
    public List<Long> heldSeatIds(long screeningId) {
        return seatMapper.selectList(
                        Wrappers.<ScreeningSeat>lambdaQuery()
                                .eq(ScreeningSeat::getScreeningId, screeningId)
                                .eq(ScreeningSeat::getStatus, "HELD")
                                .orderByAsc(ScreeningSeat::getId))
                .stream()
                .map(ScreeningSeat::getId)
                .toList();
    }

    @Transactional
    public void release(long userId, String token) {
        SeatHold hold = seatHoldMapper.selectOne(
                Wrappers.<SeatHold>lambdaQuery().eq(SeatHold::getHoldToken, token));
        if (hold == null || !hold.userId().equals(userId)) {
            throw BusinessException.notFound("HOLD_NOT_FOUND", "占座记录不存在或已失效");
        }
        releaseByToken(hold.screeningId(), token);
        seatHoldMapper.delete(
                Wrappers.<SeatHold>lambdaQuery().eq(SeatHold::getHoldToken, token));
    }

    @Transactional
    public void releaseByToken(long screeningId, String token) {
        seatMapper.releaseHold(screeningId, token);
    }

    public SeatHold requireActiveHold(long userId, String token) {
        SeatHold hold = seatHoldMapper.selectOne(
                Wrappers.<SeatHold>lambdaQuery()
                        .eq(SeatHold::getHoldToken, token)
                        .eq(SeatHold::getUserId, userId)
                        .eq(SeatHold::getConsumed, false)
                        .last("LIMIT 1"));
        if (hold == null) {
            throw BusinessException.notFound("HOLD_NOT_FOUND", "占座记录不存在或已失效");
        }
        if (hold.expiresAt().isBefore(LocalDateTime.now())) {
            throw BusinessException.conflict("HOLD_EXPIRED", "占座已过期，请重新选座");
        }
        return hold;
    }

    public List<SeatHold> listByToken(String token) {
        return seatHoldMapper.selectList(
                Wrappers.<SeatHold>lambdaQuery()
                        .eq(SeatHold::getHoldToken, token)
                        .eq(SeatHold::getConsumed, false));
    }

    @Transactional
    public int consume(long userId, String token) {
        return seatHoldMapper.consume(token, userId);
    }

    private void releaseInFreshTransaction(long screeningId, String token) {
        try {
            transactionTemplate.executeWithoutResult(
                    status -> seatMapper.releaseHold(screeningId, token));
        } catch (RuntimeException ignored) {
            // A cleanup failure must not hide the original seat conflict.
        }
    }

    public record HoldResult(
            String holdToken,
            long screeningId,
            List<Long> seatIds,
            String expiresAt,
            int totalAmount) {
    }
}

