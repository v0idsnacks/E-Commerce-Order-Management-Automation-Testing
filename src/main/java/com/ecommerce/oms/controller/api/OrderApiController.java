package com.ecommerce.oms.controller.api;

import com.ecommerce.oms.dto.CreateReturnRequest;
import com.ecommerce.oms.dto.OrderDetailResponse;
import com.ecommerce.oms.dto.OrderResponse;
import com.ecommerce.oms.dto.ReturnResponse;
import com.ecommerce.oms.service.OrderService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/orders")
public class OrderApiController {

    private final OrderService orderService;

    public OrderApiController(OrderService orderService) {
        this.orderService = orderService;
    }

    @GetMapping
    public ResponseEntity<List<OrderResponse>> myOrders(Authentication auth) {
        return ResponseEntity.ok(orderService.getMyOrders(auth.getName()));
    }

    @GetMapping("/{id}")
    public ResponseEntity<OrderDetailResponse> orderDetail(Authentication auth, @PathVariable Long id) {
        return ResponseEntity.ok(orderService.getOrderDetail(auth.getName(), id));
    }

    @PostMapping("/{id}/cancel")
    public ResponseEntity<OrderResponse> cancelOrder(Authentication auth, @PathVariable Long id) {
        return ResponseEntity.ok(orderService.cancelOrder(auth.getName(), id));
    }

    @PostMapping("/{id}/return")
    public ResponseEntity<ReturnResponse> requestReturn(
            Authentication auth,
            @PathVariable Long id,
            @Valid @RequestBody CreateReturnRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(orderService.requestReturn(auth.getName(), id, request.getReason()));
    }
}
