package com.ecommerce.oms.dto;

import java.util.List;

public record OrderDetailResponse(
        OrderResponse order,
        List<OrderStatusHistoryResponse> trackingHistory,
        List<ReturnResponse> returns,
        boolean canCancel,
        boolean canRequestReturn
) {}
