package com.curtain.ticket.payment;

import com.curtain.ticket.security.CurrentUser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class PaymentController {

    private final PaymentService paymentService;

    public PaymentController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    @PostMapping("/orders/{orderNo}/pay")
    public PaymentService.PaymentView pay(@PathVariable String orderNo) {
        return paymentService.pay(CurrentUser.id(), orderNo);
    }

    @PostMapping("/payments/callback/mock")
    public PaymentService.PaymentView callback(@Valid @RequestBody CallbackRequest request) {
        return paymentService.callback(
                request.orderNo(), request.providerTradeNo(), request.amount(), request.signature());
    }

    public record CallbackRequest(
            @NotBlank String orderNo,
            @NotBlank String providerTradeNo,
            @Positive int amount,
            @NotBlank String signature) {
    }
}

