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
import org.springframework.web.bind.annotation.PutMapping;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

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

    @GetMapping("/cinemas/{cinemaId}/orders/{orderNo}")
    public AdminService.AdminOrderView order(
            @PathVariable long cinemaId, @PathVariable String orderNo) {
        return adminService.order(cinemaId, orderNo);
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

    @GetMapping("/cinemas/{cinemaId}/screenings/{screeningId}/seats")
    public AdminService.ScreeningSeatView screeningSeats(
            @PathVariable long cinemaId, @PathVariable long screeningId) {
        return adminService.screeningSeats(cinemaId, screeningId);
    }

    @PutMapping("/cinemas/{cinemaId}/screenings/{screeningId}")
    public AdminService.ScreeningRow updateScreening(
            @PathVariable long cinemaId,
            @PathVariable long screeningId,
            @Valid @RequestBody CreateScreeningRequest request) {
        return adminService.updateScreening(cinemaId, screeningId, request.movieId(),
                request.hallId(), request.startsAt(), request.basePrice(),
                request.language(), request.format());
    }

    @GetMapping("/cinemas/{cinemaId}/halls")
    public List<AdminService.HallView> halls(@PathVariable long cinemaId) {
        return adminService.halls(cinemaId);
    }

    @PostMapping("/cinemas/{cinemaId}/halls")
    public AdminService.HallView createHall(
            @PathVariable long cinemaId,
            @Valid @RequestBody CreateHallRequest request) {
        return adminService.createHall(cinemaId, request.name(), request.seatRows(),
                request.seatColumns(), request.screenType());
    }

    @PutMapping("/cinemas/{cinemaId}/halls/{hallId}")
    public AdminService.HallView updateHall(
            @PathVariable long cinemaId,
            @PathVariable long hallId,
            @Valid @RequestBody CreateHallRequest request) {
        return adminService.updateHall(cinemaId, hallId, request.name(), request.seatRows(),
                request.seatColumns(), request.screenType());
    }

    @GetMapping("/cinemas/{cinemaId}/checkins")
    public List<AdminService.CheckinView> checkins(@PathVariable long cinemaId) {
        return adminService.checkins(cinemaId);
    }

    @GetMapping("/cinemas/{cinemaId}/reviews")
    public List<AdminService.ReviewModerationView> reviews(
            @PathVariable long cinemaId,
            @RequestParam(required = false) Long movieId) {
        return movieId == null
                ? adminService.reviews(cinemaId)
                : adminService.reviews(cinemaId, movieId);
    }

    @PostMapping("/cinemas/{cinemaId}/reviews/{reviewId}/status")
    public void updateReviewStatus(
            @PathVariable long cinemaId,
            @PathVariable long reviewId,
            @Valid @RequestBody ReviewStatusRequest request) {
        adminService.updateReviewStatus(cinemaId, reviewId, request.status());
    }

    @GetMapping("/cinemas/{cinemaId}/statistics")
    public AdminService.StatisticsView statistics(
            @PathVariable long cinemaId,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return adminService.statistics(cinemaId, from, to);
    }

    public record ReviewStatusRequest(@NotBlank(message = "点评状态不能为空") String status) {
    }

    public record CreateHallRequest(
            @NotBlank(message = "请填写影厅名称")
            @Size(max = 60, message = "影厅名称最多 60 个字符")
            String name,
            @Min(value = 1, message = "座位行数必须大于 0")
            @Max(value = 30, message = "座位行数不能超过 30")
            int seatRows,
            @Min(value = 1, message = "座位列数必须大于 0")
            @Max(value = 40, message = "座位列数不能超过 40")
            int seatColumns,
            String screenType) {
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

