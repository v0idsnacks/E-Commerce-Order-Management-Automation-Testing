package com.ecommerce.oms.dto;

import java.math.BigDecimal;
import java.util.Map;

public record SalesReportResponse(
        long totalOrders,
        long revenueOrders,
        BigDecimal totalRevenue,
        BigDecimal totalDiscounts,
        BigDecimal totalDeliveryFees,
        Map<String, Long> ordersByStatus
) {}
