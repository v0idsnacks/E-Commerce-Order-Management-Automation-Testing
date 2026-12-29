package com.ecommerce.oms.dto;

import java.math.BigDecimal;

public record CartItemResponse(
        Long itemId,
        Long productId,
        String sku,
        String productName,
        BigDecimal unitPrice,
        int quantity,
        int availableStock,
        BigDecimal lineTotal
) {}
