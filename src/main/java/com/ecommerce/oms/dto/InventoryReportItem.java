package com.ecommerce.oms.dto;

import java.math.BigDecimal;

public record InventoryReportItem(
        Long id,
        String sku,
        String name,
        String category,
        BigDecimal price,
        int stockQuantity,
        String stockState
) {}
