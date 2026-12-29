package com.ecommerce.oms.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public class PaymentCallbackRequest {

    @NotNull(message = "Order ID is required")
    private Long orderId;

    @NotBlank(message = "Idempotency key is required")
    private String idempotencyKey;

    // SUCCESS, FAILURE, or PENDING.
    @NotBlank(message = "Outcome is required")
    private String outcome;

    public Long getOrderId() {
        return orderId;
    }

    public void setOrderId(Long orderId) {
        this.orderId = orderId;
    }

    public String getIdempotencyKey() {
        return idempotencyKey;
    }

    public void setIdempotencyKey(String idempotencyKey) {
        this.idempotencyKey = idempotencyKey;
    }

    public String getOutcome() {
        return outcome;
    }

    public void setOutcome(String outcome) {
        this.outcome = outcome;
    }
}
