package com.ecommerce.oms.dto;

import com.ecommerce.oms.entity.PaymentMethod;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public class CheckoutRequest {

    @NotBlank(message = "Shipping address is required")
    @Size(max = 500, message = "Shipping address must be at most 500 characters")
    private String shippingAddress;

    @NotNull(message = "Payment method is required")
    private PaymentMethod paymentMethod = PaymentMethod.UPI;

    // Simulated payment outcome for testing: SUCCESS, FAILURE, or PENDING.
    @NotBlank(message = "Payment outcome is required")
    private String paymentOutcome = "SUCCESS";

    // Unique key prevents duplicate orders when a request is retried (BR-10).
    @NotBlank(message = "Idempotency key is required")
    @Size(max = 100)
    private String idempotencyKey;

    public String getShippingAddress() {
        return shippingAddress;
    }

    public void setShippingAddress(String shippingAddress) {
        this.shippingAddress = shippingAddress;
    }

    public PaymentMethod getPaymentMethod() {
        return paymentMethod;
    }

    public void setPaymentMethod(PaymentMethod paymentMethod) {
        this.paymentMethod = paymentMethod;
    }

    public String getPaymentOutcome() {
        return paymentOutcome;
    }

    public void setPaymentOutcome(String paymentOutcome) {
        this.paymentOutcome = paymentOutcome;
    }

    public String getIdempotencyKey() {
        return idempotencyKey;
    }

    public void setIdempotencyKey(String idempotencyKey) {
        this.idempotencyKey = idempotencyKey;
    }
}
