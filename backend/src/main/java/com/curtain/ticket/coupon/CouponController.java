package com.curtain.ticket.coupon;

import com.curtain.ticket.security.CurrentUser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class CouponController {

    private final CouponService couponService;

    public CouponController(CouponService couponService) {
        this.couponService = couponService;
    }

    @GetMapping("/coupons/offers")
    public List<CouponService.CouponOfferView> offers(
            @RequestParam(required = false) Long cinemaId,
            @RequestParam(required = false) String cityCode) {
        return couponService.offers(cinemaId, cityCode);
    }

    @GetMapping("/me/coupons")
    public List<CouponService.MyCouponView> mine() {
        return couponService.mine(CurrentUser.id());
    }

    @GetMapping("/coupons/available")
    public List<CouponService.MyCouponView> available(@RequestParam long cinemaId) {
        return couponService.availableForCinema(CurrentUser.id(), cinemaId);
    }

    @PostMapping("/coupons/{templateId}/claims")
    public CouponService.CouponClaimView claim(@PathVariable long templateId) {
        return couponService.claim(CurrentUser.id(), templateId);
    }

    @GetMapping("/admin/cinemas/{cinemaId}/coupons")
    @PreAuthorize("hasRole('CINEMA_ADMIN')")
    public List<CouponService.CouponTemplateView> adminTemplates(@PathVariable long cinemaId) {
        return couponService.adminTemplates(cinemaId);
    }

    @PostMapping("/admin/cinemas/{cinemaId}/coupons")
    @PreAuthorize("hasRole('CINEMA_ADMIN')")
    public CouponService.CouponTemplateView create(
            @PathVariable long cinemaId,
            @Valid @RequestBody CreateCouponRequest request) {
        return couponService.createTemplate(CurrentUser.id(), cinemaId, request.name(),
                request.discountAmount(), request.minSpend(), request.totalStock(),
                request.startsAt(), request.endsAt());
    }

    public record CreateCouponRequest(
            @NotBlank(message = "请填写优惠券名称") String name,
            @Positive(message = "优惠金额必须大于 0") int discountAmount,
            @Positive(message = "使用门槛必须大于 0") int minSpend,
            @Positive(message = "库存必须大于 0") int totalStock,
            LocalDateTime startsAt,
            LocalDateTime endsAt) {
    }
}
