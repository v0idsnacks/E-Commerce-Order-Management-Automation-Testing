package com.ecommerce.oms.controller.web;

import com.ecommerce.oms.dto.CartResponse;
import com.ecommerce.oms.dto.CheckoutRequest;
import com.ecommerce.oms.dto.OrderResponse;
import com.ecommerce.oms.exception.ApiException;
import com.ecommerce.oms.service.CartService;
import com.ecommerce.oms.service.CheckoutService;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;

@Controller
@RequestMapping("/checkout")
public class CheckoutPageController {

    private final CartService cartService;
    private final CheckoutService checkoutService;

    public CheckoutPageController(CartService cartService, CheckoutService checkoutService) {
        this.cartService = cartService;
        this.checkoutService = checkoutService;
    }

    @GetMapping
    public String checkoutPage(Authentication auth, Model model) {
        CartResponse cart = cartService.getCart(auth.getName());
        if (cart.items().isEmpty()) {
            return "redirect:/cart";
        }
        CheckoutRequest form = new CheckoutRequest();
        // Pre-fill a unique idempotency key per checkout page load to prevent double-submit duplicates.
        form.setIdempotencyKey(UUID.randomUUID().toString());
        model.addAttribute("cart", cart);
        model.addAttribute("checkoutRequest", form);
        return "checkout/form";
    }

    @PostMapping
    public String checkoutSubmit(
            Authentication auth,
            @Valid @ModelAttribute("checkoutRequest") CheckoutRequest request,
            BindingResult bindingResult,
            Model model) {
        if (bindingResult.hasErrors()) {
            model.addAttribute("cart", cartService.getCart(auth.getName()));
            return "checkout/form";
        }
        try {
            OrderResponse order = checkoutService.checkout(auth.getName(), request);
            model.addAttribute("order", order);
            return "checkout/result";
        } catch (ApiException ex) {
            model.addAttribute("cart", cartService.getCart(auth.getName()));
            model.addAttribute("errorMessage", ex.getMessage());
            return "checkout/form";
        }
    }
}
