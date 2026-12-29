package com.ecommerce.oms.dto;

import com.ecommerce.oms.entity.ReturnRequestEntity;
import java.math.BigDecimal;
import java.time.LocalDateTime;

public record ReturnResponse(
        Long id,
        Long orderId,
        String orderNumber,
        String reason,
        String status,
        BigDecimal refundAmount,
        String adminNote,
        LocalDateTime requestedAt,
        LocalDateTime processedAt
) {
    public static ReturnResponse from(ReturnRequestEntity entity) {
        return new ReturnResponse(
                entity.getId(),
                entity.getOrder().getId(),
                entity.getOrder().getOrderNumber(),
                entity.getReason(),
                entity.getStatus().name(),
                entity.getRefundAmount(),
                entity.getAdminNote(),
                entity.getRequestedAt(),
                entity.getProcessedAt()
        );
    }
}
