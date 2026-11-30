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

@RestController
@RequestMapping("/api/v1/admin")
@PreAuthorize("hasAnyRole('CINEMA_ADMIN', 'CHECKIN_STAFF', 'PLATFORM_ADMIN')")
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
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return adminService.orders(cinemaId, date);
    }
}

