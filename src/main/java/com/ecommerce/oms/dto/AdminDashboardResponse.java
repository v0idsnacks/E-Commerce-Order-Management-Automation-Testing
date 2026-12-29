package com.ecommerce.oms.dto;

import java.util.List;

public record AdminDashboardResponse(
        SalesReportResponse sales,
        long totalProducts,
        long lowStockCount,
        long outOfStockCount,
        long pendingReturnsCount,
        List<InventoryReportItem> attentionInventory
) {}
