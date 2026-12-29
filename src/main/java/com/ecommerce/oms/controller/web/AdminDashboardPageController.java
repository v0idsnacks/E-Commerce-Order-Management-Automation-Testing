package com.ecommerce.oms.controller.web;

import com.ecommerce.oms.entity.OrderStatus;
import com.ecommerce.oms.exception.ApiException;
import com.ecommerce.oms.service.AdminReportService;
import com.ecommerce.oms.service.OrderService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/admin")
@PreAuthorize("hasRole('ADMIN')")
public class AdminDashboardPageController {

    private final AdminReportService reportService;
    private final OrderService orderService;

    public AdminDashboardPageController(AdminReportService reportService, OrderService orderService) {
        this.reportService = reportService;
        this.orderService = orderService;
    }

    @GetMapping("/dashboard")
    public String dashboard(Model model) {
        model.addAttribute("dashboard", reportService.getDashboard());
        return "admin/dashboard";
    }

    @GetMapping("/orders")
    public String allOrders(Model model) {
        model.addAttribute("orders", orderService.getAllOrdersForAdmin());
        model.addAttribute("statuses", OrderStatus.values());
        return "admin/orders";
    }

    @PostMapping("/orders/{id}/status")
    public String updateOrderStatus(
            @PathVariable Long id,
            @RequestParam OrderStatus status,
            @RequestParam(required = false) String note,
            RedirectAttributes redirect) {
        try {
            orderService.adminUpdateStatus(id, status, note);
            redirect.addFlashAttribute("successMessage", "Order status updated to " + status + ".");
        } catch (ApiException ex) {
            redirect.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/admin/orders";
    }

    @GetMapping("/returns")
    public String allReturns(Model model) {
        model.addAttribute("returns", orderService.getAllReturnsForAdmin());
        return "admin/returns";
    }

    @PostMapping("/returns/{id}/approve")
    public String approveReturn(@PathVariable Long id, RedirectAttributes redirect) {
        try {
            orderService.adminProcessReturn(id, true, "Approved via admin dashboard");
            redirect.addFlashAttribute("successMessage", "Return approved and refund issued.");
        } catch (ApiException ex) {
            redirect.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/admin/returns";
    }

    @PostMapping("/returns/{id}/reject")
    public String rejectReturn(@PathVariable Long id, RedirectAttributes redirect) {
        try {
            orderService.adminProcessReturn(id, false, "Rejected via admin dashboard");
            redirect.addFlashAttribute("successMessage", "Return request rejected.");
        } catch (ApiException ex) {
            redirect.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/admin/returns";
    }
}
