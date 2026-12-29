package com.ecommerce.oms.dto;

import com.ecommerce.oms.entity.Payment;
import java.math.BigDecimal;
import java.time.LocalDateTime;

public record PaymentResponse(
        Long id,
        String idempotencyKey,
        String transactionRef,
        String method,
        BigDecimal amount,
        String status,
        String failureReason,
        LocalDateTime paidAt
) {
    public static PaymentResponse from(Payment payment) {
        return new PaymentResponse(
                payment.getId(),
                payment.getIdempotencyKey(),
                payment.getTransactionRef(),
                payment.getMethod().name(),
                payment.getAmount(),
                payment.getStatus().name(),
                payment.getFailureReason(),
                payment.getPaidAt()
        );
    }
}
