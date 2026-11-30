package com.curtain.ticket.scheduling;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.curtain.ticket.common.api.BusinessException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ScreeningService {

    private final ScreeningMapper screeningMapper;
    private final ScreeningSeatMapper seatMapper;

    public ScreeningService(ScreeningMapper screeningMapper, ScreeningSeatMapper seatMapper) {
        this.screeningMapper = screeningMapper;
        this.seatMapper = seatMapper;
    }

    @Transactional(readOnly = true)
    public List<ScreeningView> list(
            Long movieId, Long cinemaId, LocalDate date, String status) {
        LocalDateTime now = LocalDateTime.now();
        LocalDate today = now.toLocalDate();
        if (date != null && date.isBefore(today)) {
            return List.of();
        }
        LocalDateTime from = date == null || date.equals(today)
                ? now
                : date.atStartOfDay();
        LocalDateTime to = date == null ? null : date.plusDays(1).atStartOfDay();

        var query = Wrappers.<Screening>lambdaQuery()
                .eq(movieId != null, Screening::getMovieId, movieId)
                .eq(cinemaId != null, Screening::getCinemaId, cinemaId)
                .ge(Screening::getStartsAt, from)
                .lt(to != null, Screening::getStartsAt, to)
                .eq(Screening::getStatus,
                        status == null || status.isBlank() ? "ON_SALE" : status)
                .orderByAsc(Screening::getStartsAt);

        return screeningMapper.selectList(query).stream().map(this::toView).toList();
    }

    @Transactional(readOnly = true)
    public ScreeningView get(long id) {
        return toView(require(id));
    }

    @Transactional(readOnly = true)
    public SeatMap seatMap(long screeningId) {
        Screening screening = require(screeningId);
        List<SeatView> seats = seatMapper.selectList(
                        Wrappers.<ScreeningSeat>lambdaQuery()
                                .eq(ScreeningSeat::getScreeningId, screeningId)
                                .orderByAsc(ScreeningSeat::getRowNo)
                                .orderByAsc(ScreeningSeat::getColumnNo))
                .stream()
                .map(seat -> new SeatView(
                        seat.id(), seat.rowNo(), seat.columnNo(), seat.seatLabel(), seat.price(),
                        normalizeSeatStatus(seat), seat.version()))
                .toList();
        return new SeatMap(screeningId, screening.hallId(), seats);
    }

    @Transactional(readOnly = true)
    public List<ScreeningSeat> seats(long screeningId) {
        return seatMapper.selectList(
                Wrappers.<ScreeningSeat>lambdaQuery()
                        .eq(ScreeningSeat::getScreeningId, screeningId));
    }

    @Transactional(readOnly = true)
    public Screening require(long id) {
        Screening screening = screeningMapper.selectById(id);
        if (screening == null) {
            throw BusinessException.notFound("SCREENING_NOT_FOUND", "场次不存在");
        }
        return screening;
    }

    private String normalizeSeatStatus(ScreeningSeat seat) {
        if ("HELD".equals(seat.status())
                && seat.holdExpiresAt() != null
                && seat.holdExpiresAt().isBefore(LocalDateTime.now())) {
            return "AVAILABLE";
        }
        return seat.status();
    }

    private ScreeningView toView(Screening s) {
        return new ScreeningView(s.id(), s.movieId(), s.cinemaId(), s.hallId(),
                s.startsAt().toString(), s.endsAt().toString(), s.language(),
                s.format(), s.basePrice(), s.status());
    }

    public record ScreeningView(
            Long id,
            Long movieId,
            Long cinemaId,
            Long hallId,
            String startsAt,
            String endsAt,
            String language,
            String format,
            Integer basePrice,
            String status) {
    }

    public record SeatView(
            Long id,
            Integer row,
            Integer column,
            String label,
            Integer price,
            String status,
            Integer version) {
    }

    public record SeatMap(long screeningId, long hallId, List<SeatView> seats) {
    }
}

