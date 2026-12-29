package com.ecommerce.oms.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record OrderResponse(
        Long id,
        String orderNumber,
        Long userId,
        String customerEmail,
        String status,
        BigDecimal subtotalAmount,
        BigDecimal discountAmount,
        BigDecimal deliveryFee,
        BigDecimal totalAmount,
        String couponCode,
        String shippingAddress,
        boolean inventoryRestored,
        LocalDateTime deliveredAt,
        LocalDateTime cancelledAt,
        LocalDateTime createdAt,
        List<OrderItemResponse> items,
        PaymentResponse latestPayment
) {}
