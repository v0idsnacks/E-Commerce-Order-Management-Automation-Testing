package com.ecommerce.oms.controller.api;

import com.ecommerce.oms.dto.OrderResponse;
import com.ecommerce.oms.dto.ReturnResponse;
import com.ecommerce.oms.entity.OrderStatus;
import com.ecommerce.oms.service.OrderService;
import java.util.List;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
public class AdminOrderApiController {

    private final OrderService orderService;

    public AdminOrderApiController(OrderService orderService) {
        this.orderService = orderService;
    }

    @GetMapping("/orders")
    public ResponseEntity<List<OrderResponse>> allOrders() {
        return ResponseEntity.ok(orderService.getAllOrdersForAdmin());
    }

    @PutMapping("/orders/{id}/status")
    public ResponseEntity<OrderResponse> updateStatus(
            @PathVariable Long id, @RequestBody Map<String, String> body) {
        OrderStatus newStatus = OrderStatus.valueOf(body.get("status").trim().toUpperCase());
        String note = body.getOrDefault("note", "");
        return ResponseEntity.ok(orderService.adminUpdateStatus(id, newStatus, note));
    }

    @GetMapping("/returns")
    public ResponseEntity<List<ReturnResponse>> allReturns() {
        return ResponseEntity.ok(orderService.getAllReturnsForAdmin());
    }

    @PostMapping("/returns/{id}/approve")
    public ResponseEntity<ReturnResponse> approveReturn(
            @PathVariable Long id, @RequestBody(required = false) Map<String, String> body) {
        String note = body != null ? body.getOrDefault("note", "") : "";
        return ResponseEntity.ok(orderService.adminProcessReturn(id, true, note));
    }

    @PostMapping("/returns/{id}/reject")
    public ResponseEntity<ReturnResponse> rejectReturn(
            @PathVariable Long id, @RequestBody(required = false) Map<String, String> body) {
        String note = body != null ? body.getOrDefault("note", "") : "";
        return ResponseEntity.ok(orderService.adminProcessReturn(id, false, note));
    }
}
