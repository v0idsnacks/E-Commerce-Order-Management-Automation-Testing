package com.ecommerce.oms.dto;

import com.ecommerce.oms.entity.OrderStatusHistory;
import java.time.LocalDateTime;

public record OrderStatusHistoryResponse(
        String fromStatus,
        String toStatus,
        String note,
        LocalDateTime changedAt
) {
    public static OrderStatusHistoryResponse from(OrderStatusHistory h) {
        return new OrderStatusHistoryResponse(
                h.getFromStatus(),
                h.getToStatus(),
                h.getNote(),
                h.getChangedAt()
        );
    }
}
