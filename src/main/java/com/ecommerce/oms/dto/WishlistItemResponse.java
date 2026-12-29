package com.ecommerce.oms.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record WishlistItemResponse(
        Long id,
        Long productId,
        String sku,
        String productName,
        String category,
        BigDecimal price,
        int stockQuantity,
        boolean inStock,
        LocalDateTime createdAt
) {}
