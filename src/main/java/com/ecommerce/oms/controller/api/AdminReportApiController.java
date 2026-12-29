package com.ecommerce.oms.controller.api;

import com.ecommerce.oms.dto.AdminDashboardResponse;
import com.ecommerce.oms.dto.InventoryReportItem;
import com.ecommerce.oms.dto.SalesReportResponse;
import com.ecommerce.oms.service.AdminReportService;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/reports")
@PreAuthorize("hasRole('ADMIN')")
public class AdminReportApiController {

    private final AdminReportService reportService;

    public AdminReportApiController(AdminReportService reportService) {
        this.reportService = reportService;
    }

    @GetMapping("/dashboard")
    public ResponseEntity<AdminDashboardResponse> dashboard() {
        return ResponseEntity.ok(reportService.getDashboard());
    }

    @GetMapping("/sales")
    public ResponseEntity<SalesReportResponse> sales() {
        return ResponseEntity.ok(reportService.getSalesReport());
    }

    @GetMapping("/inventory")
    public ResponseEntity<List<InventoryReportItem>> inventory(
            @RequestParam(defaultValue = "false") boolean lowStockOnly) {
        return ResponseEntity.ok(reportService.getInventoryReport(lowStockOnly));
    }
}
