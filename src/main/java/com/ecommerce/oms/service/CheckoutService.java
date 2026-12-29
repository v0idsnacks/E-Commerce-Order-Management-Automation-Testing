package com.ecommerce.oms.service;

import com.ecommerce.oms.dto.CheckoutRequest;
import com.ecommerce.oms.dto.OrderItemResponse;
import com.ecommerce.oms.dto.OrderResponse;
import com.ecommerce.oms.dto.PaymentCallbackRequest;
import com.ecommerce.oms.dto.PaymentResponse;
import com.ecommerce.oms.entity.Cart;
import com.ecommerce.oms.entity.CartItem;
import com.ecommerce.oms.entity.Coupon;
import com.ecommerce.oms.entity.InventoryChangeType;
import com.ecommerce.oms.entity.InventoryTransaction;
import com.ecommerce.oms.entity.Order;
import com.ecommerce.oms.entity.OrderItem;
import com.ecommerce.oms.entity.OrderStatus;
import com.ecommerce.oms.entity.OrderStatusHistory;
import com.ecommerce.oms.entity.Payment;
import com.ecommerce.oms.entity.PaymentStatus;
import com.ecommerce.oms.entity.Product;
import com.ecommerce.oms.exception.ApiException;
import com.ecommerce.oms.repository.InventoryTransactionRepository;
import com.ecommerce.oms.repository.OrderRepository;
import com.ecommerce.oms.repository.OrderStatusHistoryRepository;
import com.ecommerce.oms.repository.PaymentRepository;
import com.ecommerce.oms.repository.ProductRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CheckoutService {

    private final CartService cartService;
    private final PricingService pricingService;
    private final ProductRepository productRepository;
    private final OrderRepository orderRepository;
    private final PaymentRepository paymentRepository;
    private final OrderStatusHistoryRepository statusHistoryRepository;
    private final InventoryTransactionRepository inventoryTxRepository;

    public CheckoutService(
            CartService cartService,
            PricingService pricingService,
            ProductRepository productRepository,
            OrderRepository orderRepository,
            PaymentRepository paymentRepository,
            OrderStatusHistoryRepository statusHistoryRepository,
            InventoryTransactionRepository inventoryTxRepository) {
        this.cartService = cartService;
        this.pricingService = pricingService;
        this.productRepository = productRepository;
        this.orderRepository = orderRepository;
        this.paymentRepository = paymentRepository;
        this.statusHistoryRepository = statusHistoryRepository;
        this.inventoryTxRepository = inventoryTxRepository;
    }

    @Transactional
    public OrderResponse checkout(String userEmail, CheckoutRequest request) {
        String idempotencyKey = request.getIdempotencyKey().trim();

        // BR-10: Repeated requests with the same idempotency key return the existing order.
        Optional<Order> existing = orderRepository.findByIdempotencyKey(idempotencyKey);
        if (existing.isPresent()) {
            return toOrderResponse(existing.get());
        }

        Cart cart = cartService.getOrCreateCart(userEmail);
        if (cart.getItems().isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Your cart is empty");
        }

        // BR-15: Lock products in ascending product_id order to prevent overselling and deadlocks.
        List<CartItem> sortedItems = cart.getItems().stream()
                .sorted(Comparator.comparing(item -> item.getProduct().getId()))
                .toList();

        Map<Long, Product> lockedProducts = new HashMap<>();
        for (CartItem item : sortedItems) {
            Long productId = item.getProduct().getId();
            Product locked = productRepository.findByIdForUpdate(productId)
                    .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Product not found"));
            validateForCheckout(locked, item.getQuantity());
            lockedProducts.put(productId, locked);
        }

        BigDecimal subtotal = calculateSubtotal(sortedItems, lockedProducts);
        Coupon coupon = resolveValidCoupon(cart.getCoupon(), subtotal);
        BigDecimal discount = pricingService.calculateDiscount(subtotal, coupon);
        BigDecimal deliveryFee = pricingService.calculateDeliveryFee(subtotal);
        BigDecimal totalAmount = pricingService.calculateFinalTotal(subtotal, discount, deliveryFee);

        Order order = createOrder(cart, sortedItems, lockedProducts, coupon, subtotal, discount,
                deliveryFee, totalAmount, request.getShippingAddress().trim(), idempotencyKey);

        String outcome = normalizeOutcome(request.getPaymentOutcome());
        Payment payment = createPayment(order, request, idempotencyKey, totalAmount, outcome);

        if ("SUCCESS".equals(outcome)) {
            deductInventoryAndConfirm(order, lockedProducts);
            if (coupon != null) {
                coupon.setUsedCount(coupon.getUsedCount() + 1);
            }
            // Clear the cart only when the order is confirmed.
            cart.getItems().clear();
            cart.setCoupon(null);
        } else if ("FAILURE".equals(outcome)) {
            // BR-09: Failed payments must never create confirmed orders or deduct stock.
            order.setStatus(OrderStatus.PAYMENT_FAILED);
            recordStatusChange(order, OrderStatus.PENDING_PAYMENT.name(),
                    OrderStatus.PAYMENT_FAILED.name(), "Simulated payment failure");
        } else {
            // PENDING keeps cart cleared? No, keep order in PENDING_PAYMENT without deducting stock yet.
            recordStatusChange(order, null, OrderStatus.PENDING_PAYMENT.name(), "Payment pending confirmation");
        }

        return toOrderResponse(order, payment);
    }

    @Transactional
    public OrderResponse handlePaymentCallback(String userEmail, PaymentCallbackRequest request) {
        // BR-10: Duplicate callback with an already-processed idempotency key is a no-op.
        Optional<Payment> existingPayment = paymentRepository.findByIdempotencyKey(request.getIdempotencyKey().trim());
        if (existingPayment.isPresent()) {
            return toOrderResponse(existingPayment.get().getOrder(), existingPayment.get());
        }

        Order order = orderRepository.findById(request.getOrderId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Order not found"));

        if (!order.getUser().getEmail().equalsIgnoreCase(userEmail)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "You cannot modify another customer's order");
        }

        if (order.getStatus() != OrderStatus.PENDING_PAYMENT) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "Payment callback is only allowed for PENDING_PAYMENT orders");
        }

        String outcome = normalizeOutcome(request.getOutcome());
        Payment payment = new Payment();
        payment.setOrder(order);
        payment.setIdempotencyKey(request.getIdempotencyKey().trim());
        payment.setTransactionRef("TXN-" + UUID.randomUUID().toString().substring(0, 12).toUpperCase());
        payment.setAmount(order.getTotalAmount());

        if ("SUCCESS".equals(outcome)) {
            Map<Long, Product> lockedProducts = lockOrderProductsInOrder(order);
            for (OrderItem item : order.getItems()) {
                validateForCheckout(lockedProducts.get(item.getProduct().getId()), item.getQuantity());
            }
            payment.setStatus(PaymentStatus.SUCCESS);
            payment.setPaidAt(LocalDateTime.now());
            paymentRepository.save(payment);
            deductInventoryAndConfirm(order, lockedProducts);
        } else if ("FAILURE".equals(outcome)) {
            payment.setStatus(PaymentStatus.FAILED);
            payment.setFailureReason("Simulated payment gateway failure");
            paymentRepository.save(payment);
            order.setStatus(OrderStatus.PAYMENT_FAILED);
            recordStatusChange(order, OrderStatus.PENDING_PAYMENT.name(),
                    OrderStatus.PAYMENT_FAILED.name(), "Payment callback reported failure");
        } else {
            payment.setStatus(PaymentStatus.PENDING);
            paymentRepository.save(payment);
        }

        return toOrderResponse(order, payment);
    }

    public OrderResponse toOrderResponse(Order order) {
        List<Payment> payments = paymentRepository.findByOrderIdOrderByCreatedAtDesc(order.getId());
        Payment latest = payments.isEmpty() ? null : payments.get(0);
        return toOrderResponse(order, latest);
    }

    public OrderResponse toOrderResponse(Order order, Payment latestPayment) {
        List<OrderItemResponse> itemResponses = order.getItems().stream()
                .map(i -> new OrderItemResponse(
                        i.getId(),
                        i.getProduct().getId(),
                        i.getProductName(),
                        i.getUnitPrice(),
                        i.getQuantity(),
                        i.getLineTotal()))
                .toList();

        return new OrderResponse(
                order.getId(),
                order.getOrderNumber(),
                order.getUser().getId(),
                order.getUser().getEmail(),
                order.getStatus().name(),
                order.getSubtotalAmount(),
                order.getDiscountAmount(),
                order.getDeliveryFee(),
                order.getTotalAmount(),
                order.getCoupon() != null ? order.getCoupon().getCode() : null,
                order.getShippingAddress(),
                order.isInventoryRestored(),
                order.getDeliveredAt(),
                order.getCancelledAt(),
                order.getCreatedAt(),
                itemResponses,
                latestPayment != null ? PaymentResponse.from(latestPayment) : null
        );
    }

    private void validateForCheckout(Product product, int quantity) {
        if (!product.isActive()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, product.getName() + " is no longer available");
        }
        if (quantity < 1 || quantity > CartService.MAX_QTY_PER_PRODUCT) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Quantity must be between 1 and 10");
        }
        if (quantity > product.getStockQuantity()) {
            throw new ApiException(HttpStatus.CONFLICT,
                    "Insufficient stock for " + product.getName() + " (available: " + product.getStockQuantity() + ")");
        }
    }

    private BigDecimal calculateSubtotal(List<CartItem> items, Map<Long, Product> lockedProducts) {
        return items.stream()
                .map(item -> lockedProducts.get(item.getProduct().getId())
                        .getPrice()
                        .multiply(BigDecimal.valueOf(item.getQuantity())))
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);
    }

    private Coupon resolveValidCoupon(Coupon coupon, BigDecimal subtotal) {
        if (coupon == null) {
            return null;
        }
        if (!coupon.isCurrentlyValid() || subtotal.compareTo(coupon.getMinOrderAmount()) < 0) {
            return null;
        }
        return coupon;
    }

    private Order createOrder(
            Cart cart,
            List<CartItem> sortedItems,
            Map<Long, Product> lockedProducts,
            Coupon coupon,
            BigDecimal subtotal,
            BigDecimal discount,
            BigDecimal deliveryFee,
            BigDecimal totalAmount,
            String shippingAddress,
            String idempotencyKey) {

        Order order = new Order();
        order.setOrderNumber("ORD-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        order.setUser(cart.getUser());
        order.setCoupon(coupon);
        order.setStatus(OrderStatus.PENDING_PAYMENT);
        order.setSubtotalAmount(subtotal);
        order.setDiscountAmount(discount);
        order.setDeliveryFee(deliveryFee);
        order.setTotalAmount(totalAmount);
        order.setShippingAddress(shippingAddress);
        order.setIdempotencyKey(idempotencyKey);

        for (CartItem cartItem : sortedItems) {
            Product product = lockedProducts.get(cartItem.getProduct().getId());
            OrderItem orderItem = new OrderItem();
            orderItem.setOrder(order);
            orderItem.setProduct(product);
            orderItem.setProductName(product.getName());
            orderItem.setUnitPrice(product.getPrice());
            orderItem.setQuantity(cartItem.getQuantity());
            orderItem.setLineTotal(product.getPrice()
                    .multiply(BigDecimal.valueOf(cartItem.getQuantity()))
                    .setScale(2, RoundingMode.HALF_UP));
            order.getItems().add(orderItem);
        }

        return orderRepository.save(order);
    }

    private Payment createPayment(
            Order order, CheckoutRequest request, String idempotencyKey, BigDecimal amount, String outcome) {
        Payment payment = new Payment();
        payment.setOrder(order);
        payment.setIdempotencyKey("PAY-" + idempotencyKey);
        payment.setTransactionRef("TXN-" + UUID.randomUUID().toString().substring(0, 12).toUpperCase());
        payment.setMethod(request.getPaymentMethod());
        payment.setAmount(amount);

        if ("SUCCESS".equals(outcome)) {
            payment.setStatus(PaymentStatus.SUCCESS);
            payment.setPaidAt(LocalDateTime.now());
        } else if ("FAILURE".equals(outcome)) {
            payment.setStatus(PaymentStatus.FAILED);
            payment.setFailureReason("Simulated payment failure");
        } else {
            payment.setStatus(PaymentStatus.PENDING);
        }
        return paymentRepository.save(payment);
    }

    private void deductInventoryAndConfirm(Order order, Map<Long, Product> lockedProducts) {
        for (OrderItem item : order.getItems()) {
            Product product = lockedProducts.get(item.getProduct().getId());
            int newStock = product.getStockQuantity() - item.getQuantity();
            if (newStock < 0) {
                throw new ApiException(HttpStatus.CONFLICT, "Insufficient stock for " + product.getName());
            }
            product.setStockQuantity(newStock);

            InventoryTransaction tx = new InventoryTransaction();
            tx.setProduct(product);
            tx.setOrder(order);
            tx.setChangeType(InventoryChangeType.DEDUCT);
            tx.setQuantityDelta(-item.getQuantity());
            tx.setStockAfter(newStock);
            tx.setNote("Stock deducted for order " + order.getOrderNumber());
            inventoryTxRepository.save(tx);
        }

        String previousStatus = order.getStatus().name();
        order.setStatus(OrderStatus.CONFIRMED);
        recordStatusChange(order, previousStatus, OrderStatus.CONFIRMED.name(), "Payment confirmed and stock deducted");
    }

    private Map<Long, Product> lockOrderProductsInOrder(Order order) {
        Map<Long, Product> locked = new HashMap<>();
        order.getItems().stream()
                .map(item -> item.getProduct().getId())
                .distinct()
                .sorted()
                .forEach(id -> locked.put(id, productRepository.findByIdForUpdate(id)
                        .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Product not found"))));
        return locked;
    }

    public void recordStatusChange(Order order, String fromStatus, String toStatus, String note) {
        OrderStatusHistory history = new OrderStatusHistory();
        history.setOrder(order);
        history.setFromStatus(fromStatus);
        history.setToStatus(toStatus);
        history.setNote(note);
        statusHistoryRepository.save(history);
    }

    private String normalizeOutcome(String outcome) {
        String normalized = outcome == null ? "SUCCESS" : outcome.trim().toUpperCase();
        if (!"SUCCESS".equals(normalized) && !"FAILURE".equals(normalized) && !"PENDING".equals(normalized)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Payment outcome must be SUCCESS, FAILURE, or PENDING");
        }
        return normalized;
    }
}
