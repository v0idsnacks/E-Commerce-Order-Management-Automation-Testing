package com.ecommerce.oms.controller.web;

import com.ecommerce.oms.exception.ApiException;
import com.ecommerce.oms.service.CartService;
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
@RequestMapping("/cart")
public class CartPageController {

    private final CartService cartService;

    public CartPageController(CartService cartService) {
        this.cartService = cartService;
    }

    @GetMapping
    public String viewCart(Authentication auth, Model model) {
        model.addAttribute("cart", cartService.getCart(auth.getName()));
        return "cart/view";
    }

    @PostMapping("/add")
    public String addItem(
            Authentication auth,
            @RequestParam Long productId,
            @RequestParam(defaultValue = "1") int quantity,
            RedirectAttributes redirect) {
        try {
            cartService.addItem(auth.getName(), productId, quantity);
            redirect.addFlashAttribute("successMessage", "Added to cart.");
        } catch (ApiException ex) {
            redirect.addFlashAttribute("errorMessage", ex.getMessage());
            return "redirect:/products/" + productId;
        }
        return "redirect:/cart";
    }

    @PostMapping("/items/{productId}/update")
    public String updateQuantity(
            Authentication auth,
            @PathVariable Long productId,
            @RequestParam int quantity,
            RedirectAttributes redirect) {
        try {
            cartService.updateItemQuantity(auth.getName(), productId, quantity);
            redirect.addFlashAttribute("successMessage", "Cart updated.");
        } catch (ApiException ex) {
            redirect.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/cart";
    }

    @PostMapping("/items/{productId}/remove")
    public String removeItem(Authentication auth, @PathVariable Long productId, RedirectAttributes redirect) {
        cartService.removeItem(auth.getName(), productId);
        redirect.addFlashAttribute("successMessage", "Item removed from cart.");
        return "redirect:/cart";
    }

    @PostMapping("/clear")
    public String clearCart(Authentication auth, RedirectAttributes redirect) {
        cartService.clearCart(auth.getName());
        redirect.addFlashAttribute("successMessage", "Cart cleared.");
        return "redirect:/cart";
    }

    @PostMapping("/coupon")
    public String applyCoupon(
            Authentication auth, @RequestParam String code, RedirectAttributes redirect) {
        try {
            cartService.applyCoupon(auth.getName(), code);
            redirect.addFlashAttribute("successMessage", "Coupon applied.");
        } catch (ApiException ex) {
            redirect.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/cart";
    }

    @PostMapping("/coupon/remove")
    public String removeCoupon(Authentication auth, RedirectAttributes redirect) {
        cartService.removeCoupon(auth.getName());
        redirect.addFlashAttribute("successMessage", "Coupon removed.");
        return "redirect:/cart";
    }
}
