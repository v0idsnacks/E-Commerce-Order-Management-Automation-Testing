package com.ecommerce.oms.controller.web;

import com.ecommerce.oms.exception.ApiException;
import com.ecommerce.oms.service.OrderService;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/orders")
public class OrderPageController {

    private final OrderService orderService;

    public OrderPageController(OrderService orderService) {
        this.orderService = orderService;
    }

    @GetMapping
    public String listOrders(Authentication auth, Model model) {
        model.addAttribute("orders", orderService.getMyOrders(auth.getName()));
        return "orders/list";
    }

    @GetMapping("/{id}")
    public String orderDetail(Authentication auth, @PathVariable Long id, Model model) {
        model.addAttribute("detail", orderService.getOrderDetail(auth.getName(), id));
        return "orders/detail";
    }

    @PostMapping("/{id}/cancel")
    public String cancelOrder(
            Authentication auth, @PathVariable Long id, RedirectAttributes redirect) {
        try {
            orderService.cancelOrder(auth.getName(), id);
            redirect.addFlashAttribute("successMessage", "Order cancelled and inventory restored.");
        } catch (ApiException ex) {
            redirect.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/orders/" + id;
    }

    @PostMapping("/{id}/return")
    public String requestReturn(
            Authentication auth,
            @PathVariable Long id,
            @RequestParam String reason,
            RedirectAttributes redirect) {
        try {
            orderService.requestReturn(auth.getName(), id, reason);
            redirect.addFlashAttribute("successMessage", "Return request submitted.");
        } catch (ApiException ex) {
            redirect.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/orders/" + id;
    }
}
