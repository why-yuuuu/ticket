package com.curtain.ticket.admin;

import java.time.LocalDate;
import java.util.List;
import com.curtain.ticket.catalog.CatalogService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

@RestController
@RequestMapping("/api/v1/admin")
@PreAuthorize("hasRole('CINEMA_ADMIN')")
public class AdminController {

    private final AdminService adminService;

    public AdminController(AdminService adminService) {
        this.adminService = adminService;
    }

    @GetMapping("/my-cinemas")
    public List<CatalogService.CinemaView> myCinemas() {
        return adminService.accessibleCinemas();
    }

    @GetMapping("/cinemas/{cinemaId}/dashboard")
    public AdminService.Dashboard dashboard(
            @PathVariable long cinemaId,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return adminService.dashboard(cinemaId, date);
    }

    @GetMapping("/cinemas/{cinemaId}/orders")
    public List<AdminService.AdminOrderView> orders(
            @PathVariable long cinemaId,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(required = false) String status,
            @RequestParam(required = false, name = "q") String query) {
        return adminService.orders(cinemaId, date, status, query);
    }

    @GetMapping("/cinemas/{cinemaId}/screenings")
    public List<AdminService.ScreeningRow> screenings(
            @PathVariable long cinemaId,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return adminService.screenings(cinemaId, date);
    }

    @PostMapping("/cinemas/{cinemaId}/screenings")
    public AdminService.ScreeningRow createScreening(
            @PathVariable long cinemaId,
            @Valid @RequestBody CreateScreeningRequest request) {
        return adminService.createScreening(cinemaId, request.movieId(), request.hallId(),
                request.startsAt(), request.basePrice(), request.language(), request.format());
    }

    @PostMapping("/cinemas/{cinemaId}/screenings/{screeningId}/close")
    public void closeScreening(
            @PathVariable long cinemaId, @PathVariable long screeningId) {
        adminService.closeScreening(cinemaId, screeningId);
    }

    @GetMapping("/cinemas/{cinemaId}/halls")
    public List<AdminService.HallView> halls(@PathVariable long cinemaId) {
        return adminService.halls(cinemaId);
    }

    @GetMapping("/cinemas/{cinemaId}/checkins")
    public List<AdminService.CheckinView> checkins(@PathVariable long cinemaId) {
        return adminService.checkins(cinemaId);
    }

    public record CreateScreeningRequest(
            @Positive(message = "请选择影片") long movieId,
            @Positive(message = "请选择影厅") long hallId,
            @NotNull(message = "请选择开场时间") java.time.LocalDateTime startsAt,
            @Positive(message = "票价必须大于 0") int basePrice,
            String language,
            String format) {
    }
}

