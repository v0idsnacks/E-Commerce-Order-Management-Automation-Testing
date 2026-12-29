package com.ecommerce.oms.controller.api;

import com.ecommerce.oms.dto.CheckoutRequest;
import com.ecommerce.oms.dto.OrderResponse;
import com.ecommerce.oms.dto.PaymentCallbackRequest;
import com.ecommerce.oms.service.CheckoutService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class CheckoutApiController {

    private final CheckoutService checkoutService;

    public CheckoutApiController(CheckoutService checkoutService) {
        this.checkoutService = checkoutService;
    }

    @PostMapping("/checkout")
    public ResponseEntity<OrderResponse> checkout(
            Authentication auth, @Valid @RequestBody CheckoutRequest request) {
        OrderResponse order = checkoutService.checkout(auth.getName(), request);
        HttpStatus status = "PAYMENT_FAILED".equals(order.status())
                ? HttpStatus.PAYMENT_REQUIRED
                : HttpStatus.CREATED;
        return ResponseEntity.status(status).body(order);
    }

    @PostMapping("/payments/callback")
    public ResponseEntity<OrderResponse> paymentCallback(
            Authentication auth, @Valid @RequestBody PaymentCallbackRequest request) {
        return ResponseEntity.ok(checkoutService.handlePaymentCallback(auth.getName(), request));
    }
}
