package com.curtain.ticket.scheduling;

import java.time.LocalDate;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/screenings")
public class ScreeningController {

    private final ScreeningService screeningService;

    public ScreeningController(ScreeningService screeningService) {
        this.screeningService = screeningService;
    }

    @GetMapping
    public List<ScreeningService.ScreeningView> list(
            @RequestParam(required = false) Long movieId,
            @RequestParam(required = false) Long cinemaId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(required = false) String status) {
        return screeningService.list(movieId, cinemaId, date, status);
    }

    @GetMapping("/{id}")
    public ScreeningService.ScreeningView get(@PathVariable long id) {
        return screeningService.get(id);
    }

    @GetMapping("/{id}/seats")
    public ScreeningService.SeatMap seats(@PathVariable long id) {
        return screeningService.seatMap(id);
    }
}

