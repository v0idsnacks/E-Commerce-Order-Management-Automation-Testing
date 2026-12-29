package com.ecommerce.oms.controller.web;

import com.ecommerce.oms.exception.ApiException;
import com.ecommerce.oms.service.WishlistService;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/wishlist")
public class WishlistPageController {

    private final WishlistService wishlistService;

    public WishlistPageController(WishlistService wishlistService) {
        this.wishlistService = wishlistService;
    }

    @GetMapping
    public String view(Authentication auth, Model model) {
        model.addAttribute("items", wishlistService.getWishlist(auth.getName()));
        return "wishlist/view";
    }

    @PostMapping("/{productId}/add")
    public String add(Authentication auth, @PathVariable Long productId, RedirectAttributes redirect) {
        try {
            wishlistService.addToWishlist(auth.getName(), productId);
            redirect.addFlashAttribute("successMessage", "Saved to wishlist.");
        } catch (ApiException ex) {
            redirect.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/products/" + productId;
    }

    @PostMapping("/{productId}/remove")
    public String remove(Authentication auth, @PathVariable Long productId, RedirectAttributes redirect) {
        wishlistService.removeFromWishlist(auth.getName(), productId);
        redirect.addFlashAttribute("successMessage", "Removed from wishlist.");
        return "redirect:/wishlist";
    }

    @PostMapping("/{productId}/move-to-cart")
    public String moveToCart(Authentication auth, @PathVariable Long productId, RedirectAttributes redirect) {
        try {
            wishlistService.moveToCart(auth.getName(), productId);
            redirect.addFlashAttribute("successMessage", "Moved item to cart.");
            return "redirect:/cart";
        } catch (ApiException ex) {
            redirect.addFlashAttribute("errorMessage", ex.getMessage());
            return "redirect:/wishlist";
        }
    }
}
