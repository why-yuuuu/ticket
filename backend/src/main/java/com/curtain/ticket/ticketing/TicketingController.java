package com.curtain.ticket.ticketing;

import com.curtain.ticket.security.CurrentUser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class TicketingController {

    private final TicketingService ticketingService;

    public TicketingController(TicketingService ticketingService) {
        this.ticketingService = ticketingService;
    }

    @GetMapping("/me/tickets")
    public List<TicketingService.TicketView> mine() {
        return ticketingService.mine(CurrentUser.id());
    }

    @GetMapping("/tickets/{ticketNo}")
    public TicketingService.TicketView get(@PathVariable String ticketNo) {
        return ticketingService.get(CurrentUser.id(), ticketNo);
    }

    @PostMapping("/checkins")
    @PreAuthorize("hasAnyRole('CHECKIN_STAFF', 'CINEMA_ADMIN', 'PLATFORM_ADMIN')")
    public TicketingService.CheckinResult checkin(@Valid @RequestBody CheckinRequest request) {
        return ticketingService.checkin(CurrentUser.id(), request.pickupCode(), request.cinemaId());
    }

    public record CheckinRequest(
            @NotBlank(message = "取票码不能为空") String pickupCode,
            @Positive(message = "影院 ID 不正确") long cinemaId) {
    }
}

