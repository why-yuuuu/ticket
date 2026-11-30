package com.curtain.ticket.booking;

import com.curtain.ticket.security.CurrentUser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class SeatHoldController {

    private final SeatHoldService seatHoldService;

    public SeatHoldController(SeatHoldService seatHoldService) {
        this.seatHoldService = seatHoldService;
    }

    @PostMapping("/screenings/{screeningId}/seat-holds")
    public SeatHoldService.HoldResult hold(
            @PathVariable long screeningId,
            @Valid @RequestBody HoldRequest request) {
        return seatHoldService.hold(CurrentUser.id(), screeningId, request.seatIds());
    }

    @DeleteMapping("/seat-holds/{token}")
    public void release(@PathVariable String token) {
        seatHoldService.release(CurrentUser.id(), token);
    }

    public record HoldRequest(
            @NotEmpty(message = "请至少选择一个座位")
            @Size(max = 8, message = "单笔最多选择 8 个座位")
            List<Long> seatIds,
            String clientRequestId) {
    }
}

