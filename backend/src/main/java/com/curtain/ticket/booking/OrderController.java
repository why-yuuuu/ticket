package com.curtain.ticket.booking;

import com.curtain.ticket.security.CurrentUser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class OrderController {

    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @PostMapping("/orders")
    public OrderService.OrderView create(@Valid @RequestBody CreateOrderRequest request) {
        return orderService.create(CurrentUser.id(), request.holdToken(), request.contactName(),
                request.contactPhone(), request.idempotencyKey());
    }

    @GetMapping("/orders/{orderNo}")
    public OrderService.OrderView get(@PathVariable String orderNo) {
        return orderService.findForUser(CurrentUser.id(), orderNo);
    }

    @GetMapping("/me/orders")
    public List<OrderService.OrderView> mine() {
        return orderService.listForUser(CurrentUser.id());
    }

    @PostMapping("/orders/{orderNo}/cancel")
    public void cancel(@PathVariable String orderNo) {
        orderService.cancel(CurrentUser.id(), orderNo);
    }

    @PostMapping("/orders/{orderNo}/coupon")
    public OrderService.OrderView updateCoupon(
            @PathVariable String orderNo,
            @RequestBody UpdateCouponRequest request) {
        return orderService.updateCoupon(CurrentUser.id(), orderNo, request.couponClaimId());
    }

    @PostMapping("/orders/{orderNo}/refund")
    public OrderService.OrderView refund(@PathVariable String orderNo) {
        return orderService.refund(CurrentUser.id(), orderNo);
    }

    public record CreateOrderRequest(
            @NotBlank(message = "占座凭证不能为空") String holdToken,
            @NotBlank(message = "联系人不能为空")
            @Size(max = 30, message = "联系人最多 30 个字符")
            String contactName,
            @NotBlank(message = "联系电话不能为空")
            @Pattern(regexp = "^1\\d{10}$", message = "联系电话格式不正确")
            String contactPhone,
            @NotBlank(message = "幂等键不能为空") String idempotencyKey,
            Long ignoredCouponClaimId) {
    }

    public record UpdateCouponRequest(Long couponClaimId) {
    }
}

