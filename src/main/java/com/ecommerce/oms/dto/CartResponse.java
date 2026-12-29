package com.ecommerce.oms.dto;

import java.math.BigDecimal;
import java.util.List;

public record CartResponse(
        Long cartId,
        List<CartItemResponse> items,
        int totalItems,
        BigDecimal subtotal,
        String couponCode,
        BigDecimal discountAmount,
        BigDecimal deliveryFee,
        BigDecimal totalAmount
) {}
