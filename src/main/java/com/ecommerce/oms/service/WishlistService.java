package com.ecommerce.oms.service;

import com.ecommerce.oms.dto.WishlistItemResponse;
import com.ecommerce.oms.entity.Product;
import com.ecommerce.oms.entity.User;
import com.ecommerce.oms.entity.WishlistItem;
import com.ecommerce.oms.exception.ApiException;
import com.ecommerce.oms.repository.ProductRepository;
import com.ecommerce.oms.repository.UserRepository;
import com.ecommerce.oms.repository.WishlistItemRepository;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class WishlistService {

    private final WishlistItemRepository wishlistRepository;
    private final ProductRepository productRepository;
    private final UserRepository userRepository;
    private final CartService cartService;

    public WishlistService(
            WishlistItemRepository wishlistRepository,
            ProductRepository productRepository,
            UserRepository userRepository,
            CartService cartService) {
        this.wishlistRepository = wishlistRepository;
        this.productRepository = productRepository;
        this.userRepository = userRepository;
        this.cartService = cartService;
    }

    @Transactional(readOnly = true)
    public List<WishlistItemResponse> getWishlist(String userEmail) {
        User user = findUser(userEmail);
        return wishlistRepository.findByUserIdOrderByCreatedAtDesc(user.getId())
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public WishlistItemResponse addToWishlist(String userEmail, Long productId) {
        User user = findUser(userEmail);
        Product product = productRepository.findByIdAndActiveTrue(productId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Product not found or inactive"));

        WishlistItem existing = wishlistRepository.findByUserIdAndProductId(user.getId(), productId).orElse(null);
        if (existing != null) {
            return toResponse(existing);
        }

        WishlistItem item = new WishlistItem();
        item.setUser(user);
        item.setProduct(product);
        return toResponse(wishlistRepository.save(item));
    }

    @Transactional
    public void removeFromWishlist(String userEmail, Long productId) {
        User user = findUser(userEmail);
        wishlistRepository.findByUserIdAndProductId(user.getId(), productId)
                .ifPresent(wishlistRepository::delete);
    }

    @Transactional
    public void moveToCart(String userEmail, Long productId) {
        cartService.addItem(userEmail, productId, 1);
        removeFromWishlist(userEmail, productId);
    }

    private User findUser(String userEmail) {
        return userRepository.findByEmailIgnoreCase(userEmail.trim())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "User not found"));
    }

    private WishlistItemResponse toResponse(WishlistItem item) {
        Product p = item.getProduct();
        return new WishlistItemResponse(
                item.getId(),
                p.getId(),
                p.getSku(),
                p.getName(),
                p.getCategory(),
                p.getPrice(),
                p.getStockQuantity(),
                p.getStockQuantity() > 0,
                item.getCreatedAt()
        );
    }
}
