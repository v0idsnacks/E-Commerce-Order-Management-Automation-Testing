package com.ecommerce.oms.controller.api;

import com.ecommerce.oms.dto.WishlistItemResponse;
import com.ecommerce.oms.service.WishlistService;
import java.util.List;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/wishlist")
public class WishlistApiController {

    private final WishlistService wishlistService;

    public WishlistApiController(WishlistService wishlistService) {
        this.wishlistService = wishlistService;
    }

    @GetMapping
    public ResponseEntity<List<WishlistItemResponse>> list(Authentication auth) {
        return ResponseEntity.ok(wishlistService.getWishlist(auth.getName()));
    }

    @PostMapping("/{productId}")
    public ResponseEntity<WishlistItemResponse> add(Authentication auth, @PathVariable Long productId) {
        return ResponseEntity.ok(wishlistService.addToWishlist(auth.getName(), productId));
    }

    @DeleteMapping("/{productId}")
    public ResponseEntity<Map<String, String>> remove(Authentication auth, @PathVariable Long productId) {
        wishlistService.removeFromWishlist(auth.getName(), productId);
        return ResponseEntity.ok(Map.of("message", "Removed from wishlist"));
    }

    @PostMapping("/{productId}/move-to-cart")
    public ResponseEntity<Map<String, String>> moveToCart(Authentication auth, @PathVariable Long productId) {
        wishlistService.moveToCart(auth.getName(), productId);
        return ResponseEntity.ok(Map.of("message", "Moved to cart"));
    }
}
