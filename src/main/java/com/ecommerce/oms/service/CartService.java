package com.ecommerce.oms.service;

import com.ecommerce.oms.dto.CartItemResponse;
import com.ecommerce.oms.dto.CartResponse;
import com.ecommerce.oms.entity.Cart;
import com.ecommerce.oms.entity.CartItem;
import com.ecommerce.oms.entity.Coupon;
import com.ecommerce.oms.entity.Product;
import com.ecommerce.oms.entity.User;
import com.ecommerce.oms.exception.ApiException;
import com.ecommerce.oms.repository.CartItemRepository;
import com.ecommerce.oms.repository.CartRepository;
import com.ecommerce.oms.repository.CouponRepository;
import com.ecommerce.oms.repository.ProductRepository;
import com.ecommerce.oms.repository.UserRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CartService {

    public static final int MAX_QTY_PER_PRODUCT = 10;

    private final CartRepository cartRepository;
    private final CartItemRepository cartItemRepository;
    private final ProductRepository productRepository;
    private final CouponRepository couponRepository;
    private final UserRepository userRepository;
    private final PricingService pricingService;

    public CartService(
            CartRepository cartRepository,
            CartItemRepository cartItemRepository,
            ProductRepository productRepository,
            CouponRepository couponRepository,
            UserRepository userRepository,
            PricingService pricingService) {
        this.cartRepository = cartRepository;
        this.cartItemRepository = cartItemRepository;
        this.productRepository = productRepository;
        this.couponRepository = couponRepository;
        this.userRepository = userRepository;
        this.pricingService = pricingService;
    }

    @Transactional
    public CartResponse getCart(String userEmail) {
        Cart cart = getOrCreateCart(userEmail);
        return toResponse(cart);
    }

    @Transactional
    public CartResponse addItem(String userEmail, Long productId, int quantity) {
        Cart cart = getOrCreateCart(userEmail);
        Product product = findActiveProduct(productId);

        CartItem item = cartItemRepository.findByCartIdAndProductId(cart.getId(), productId).orElse(null);
        int newQuantity = (item == null ? 0 : item.getQuantity()) + quantity;
        validateQuantity(product, newQuantity);

        if (item == null) {
            item = new CartItem();
            item.setCart(cart);
            item.setProduct(product);
            item.setQuantity(newQuantity);
            cart.getItems().add(item);
        } else {
            item.setQuantity(newQuantity);
        }

        cartRepository.flush();
        return toResponse(cart);
    }

    @Transactional
    public CartResponse updateItemQuantity(String userEmail, Long productId, int quantity) {
        Cart cart = getOrCreateCart(userEmail);
        CartItem item = cartItemRepository.findByCartIdAndProductId(cart.getId(), productId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Item not found in cart"));

        if (quantity <= 0) {
            cart.getItems().remove(item);
            cartRepository.flush();
            return toResponse(cart);
        }

        Product product = findActiveProduct(productId);
        validateQuantity(product, quantity);
        item.setQuantity(quantity);
        cartRepository.flush();
        return toResponse(cart);
    }

    @Transactional
    public CartResponse removeItem(String userEmail, Long productId) {
        Cart cart = getOrCreateCart(userEmail);
        cart.getItems().removeIf(item -> item.getProduct().getId().equals(productId));
        cartRepository.flush();
        return toResponse(cart);
    }

    @Transactional
    public CartResponse clearCart(String userEmail) {
        Cart cart = getOrCreateCart(userEmail);
        cart.getItems().clear();
        cart.setCoupon(null);
        cartRepository.flush();
        return toResponse(cart);
    }

    @Transactional
    public CartResponse applyCoupon(String userEmail, String code) {
        Cart cart = getOrCreateCart(userEmail);
        if (cart.getItems().isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Cannot apply a coupon to an empty cart");
        }

        Coupon coupon = couponRepository.findByCodeIgnoreCase(code.trim())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Coupon code not found"));

        if (!coupon.isCurrentlyValid()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Coupon is expired, inactive, or has reached its usage limit");
        }

        BigDecimal subtotal = calculateSubtotal(cart);
        if (subtotal.compareTo(coupon.getMinOrderAmount()) < 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "Minimum order amount for this coupon is ₹" + coupon.getMinOrderAmount());
        }

        // BR-08: Replacing any previous coupon enforces at most one coupon per cart.
        cart.setCoupon(coupon);
        return toResponse(cart);
    }

    @Transactional
    public CartResponse removeCoupon(String userEmail) {
        Cart cart = getOrCreateCart(userEmail);
        cart.setCoupon(null);
        return toResponse(cart);
    }

    public Cart getOrCreateCart(String userEmail) {
        User user = userRepository.findByEmailIgnoreCase(userEmail.trim())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "User not found"));
        return cartRepository.findByUserId(user.getId()).orElseGet(() -> {
            Cart created = new Cart();
            created.setUser(user);
            return cartRepository.save(created);
        });
    }

    private Product findActiveProduct(Long productId) {
        return productRepository.findByIdAndActiveTrue(productId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Product not found or inactive"));
    }

    private void validateQuantity(Product product, int quantity) {
        if (quantity < 1) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Quantity must be at least 1");
        }
        // BR-04: Max 10 units per product per order.
        if (quantity > MAX_QTY_PER_PRODUCT) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Maximum 10 units of a product allowed per order");
        }
        // BR-03: Cannot buy more than available stock.
        if (quantity > product.getStockQuantity()) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "Only " + product.getStockQuantity() + " unit(s) available for " + product.getName());
        }
    }

    private BigDecimal calculateSubtotal(Cart cart) {
        return cart.getItems().stream()
                .map(i -> i.getProduct().getPrice().multiply(BigDecimal.valueOf(i.getQuantity())))
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);
    }

    private CartResponse toResponse(Cart cart) {
        List<CartItemResponse> itemResponses = cart.getItems().stream()
                .map(item -> {
                    Product p = item.getProduct();
                    BigDecimal lineTotal = p.getPrice()
                            .multiply(BigDecimal.valueOf(item.getQuantity()))
                            .setScale(2, RoundingMode.HALF_UP);
                    return new CartItemResponse(
                            item.getId(),
                            p.getId(),
                            p.getSku(),
                            p.getName(),
                            p.getPrice(),
                            item.getQuantity(),
                            p.getStockQuantity(),
                            lineTotal
                    );
                })
                .toList();

        int totalItems = itemResponses.stream().mapToInt(CartItemResponse::quantity).sum();
        BigDecimal subtotal = itemResponses.stream()
                .map(CartItemResponse::lineTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);

        Coupon coupon = cart.getCoupon();
        BigDecimal discount = pricingService.calculateDiscount(subtotal, coupon);
        String couponCode = (coupon != null && discount.compareTo(BigDecimal.ZERO) > 0) ? coupon.getCode() : null;
        BigDecimal deliveryFee = pricingService.calculateDeliveryFee(subtotal);
        BigDecimal totalAmount = pricingService.calculateFinalTotal(subtotal, discount, deliveryFee);

        return new CartResponse(
                cart.getId(), itemResponses, totalItems, subtotal, couponCode, discount, deliveryFee, totalAmount);
    }
}
