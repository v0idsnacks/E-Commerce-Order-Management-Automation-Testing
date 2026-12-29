package com.ecommerce.oms.service;

import com.ecommerce.oms.dto.OrderDetailResponse;
import com.ecommerce.oms.dto.OrderResponse;
import com.ecommerce.oms.dto.OrderStatusHistoryResponse;
import com.ecommerce.oms.dto.ReturnResponse;
import com.ecommerce.oms.entity.InventoryChangeType;
import com.ecommerce.oms.entity.InventoryTransaction;
import com.ecommerce.oms.entity.Order;
import com.ecommerce.oms.entity.OrderItem;
import com.ecommerce.oms.entity.OrderStatus;
import com.ecommerce.oms.entity.Payment;
import com.ecommerce.oms.entity.PaymentStatus;
import com.ecommerce.oms.entity.Product;
import com.ecommerce.oms.entity.ReturnRequestEntity;
import com.ecommerce.oms.entity.ReturnStatus;
import com.ecommerce.oms.entity.Role;
import com.ecommerce.oms.entity.User;
import com.ecommerce.oms.exception.ApiException;
import com.ecommerce.oms.repository.InventoryTransactionRepository;
import com.ecommerce.oms.repository.OrderRepository;
import com.ecommerce.oms.repository.OrderStatusHistoryRepository;
import com.ecommerce.oms.repository.PaymentRepository;
import com.ecommerce.oms.repository.ProductRepository;
import com.ecommerce.oms.repository.ReturnRepository;
import com.ecommerce.oms.repository.UserRepository;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OrderService {

    public static final int RETURN_WINDOW_DAYS = 7;

    private final OrderRepository orderRepository;
    private final UserRepository userRepository;
    private final ProductRepository productRepository;
    private final PaymentRepository paymentRepository;
    private final ReturnRepository returnRepository;
    private final OrderStatusHistoryRepository historyRepository;
    private final InventoryTransactionRepository inventoryTxRepository;
    private final CheckoutService checkoutService;

    public OrderService(
            OrderRepository orderRepository,
            UserRepository userRepository,
            ProductRepository productRepository,
            PaymentRepository paymentRepository,
            ReturnRepository returnRepository,
            OrderStatusHistoryRepository historyRepository,
            InventoryTransactionRepository inventoryTxRepository,
            CheckoutService checkoutService) {
        this.orderRepository = orderRepository;
        this.userRepository = userRepository;
        this.productRepository = productRepository;
        this.paymentRepository = paymentRepository;
        this.returnRepository = returnRepository;
        this.historyRepository = historyRepository;
        this.inventoryTxRepository = inventoryTxRepository;
        this.checkoutService = checkoutService;
    }

    @Transactional(readOnly = true)
    public List<OrderResponse> getMyOrders(String userEmail) {
        User user = findUser(userEmail);
        return orderRepository.findByUserIdOrderByCreatedAtDesc(user.getId())
                .stream()
                .map(checkoutService::toOrderResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public OrderDetailResponse getOrderDetail(String userEmail, Long orderId) {
        User currentUser = findUser(userEmail);
        Order order = findOrder(orderId);
        // BR-13: A customer cannot access another customer's orders.
        ensureCanAccess(currentUser, order);

        List<OrderStatusHistoryResponse> history = historyRepository
                .findByOrderIdOrderByChangedAtAsc(orderId)
                .stream()
                .map(OrderStatusHistoryResponse::from)
                .toList();

        List<ReturnResponse> returns = returnRepository
                .findByOrderIdOrderByRequestedAtDesc(orderId)
                .stream()
                .map(ReturnResponse::from)
                .toList();

        return new OrderDetailResponse(
                checkoutService.toOrderResponse(order),
                history,
                returns,
                isCancellable(order),
                isReturnEligible(order)
        );
    }

    @Transactional
    public OrderResponse cancelOrder(String userEmail, Long orderId) {
        User currentUser = findUser(userEmail);
        Order order = findOrder(orderId);
        ensureCanAccess(currentUser, order);

        if (!isCancellable(order)) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "Order cannot be cancelled in status " + order.getStatus());
        }

        OrderStatus previous = order.getStatus();
        order.setStatus(OrderStatus.CANCELLED);
        order.setCancelledAt(LocalDateTime.now());

        // BR-11: Cancellation must restore inventory exactly once.
        if (previous == OrderStatus.CONFIRMED && !order.isInventoryRestored()) {
            restoreInventory(order, InventoryChangeType.RESTORE_CANCEL,
                    "Restored on cancellation of order " + order.getOrderNumber());
            order.setInventoryRestored(true);
            markLatestSuccessfulPaymentRefunded(order);
        }

        checkoutService.recordStatusChange(
                order, previous.name(), OrderStatus.CANCELLED.name(), "Cancelled by user");
        return checkoutService.toOrderResponse(order);
    }

    @Transactional
    public ReturnResponse requestReturn(String userEmail, Long orderId, String reason) {
        User currentUser = findUser(userEmail);
        Order order = findOrder(orderId);
        ensureCanAccess(currentUser, order);

        // BR-12: Returns allowed within 7 days of delivery.
        if (order.getStatus() != OrderStatus.DELIVERED || order.getDeliveredAt() == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Only delivered orders can be returned");
        }
        LocalDateTime deadline = order.getDeliveredAt().plusDays(RETURN_WINDOW_DAYS);
        if (LocalDateTime.now().isAfter(deadline)) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "Return window expired (must be within 7 days of delivery)");
        }

        boolean alreadyOpen = returnRepository.existsByOrderIdAndStatusIn(
                orderId, List.of(ReturnStatus.REQUESTED, ReturnStatus.APPROVED, ReturnStatus.REFUNDED));
        if (alreadyOpen) {
            throw new ApiException(HttpStatus.CONFLICT, "A return request already exists for this order");
        }

        ReturnRequestEntity req = new ReturnRequestEntity();
        req.setOrder(order);
        req.setReason(reason.trim());
        req.setStatus(ReturnStatus.REQUESTED);
        req.setRefundAmount(order.getTotalAmount());
        ReturnRequestEntity saved = returnRepository.save(req);

        order.setStatus(OrderStatus.RETURN_REQUESTED);
        checkoutService.recordStatusChange(
                order, OrderStatus.DELIVERED.name(), OrderStatus.RETURN_REQUESTED.name(),
                "Return requested: " + reason.trim());

        return ReturnResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public List<OrderResponse> getAllOrdersForAdmin() {
        return orderRepository.findAllByOrderByCreatedAtDesc()
                .stream()
                .map(checkoutService::toOrderResponse)
                .toList();
    }

    @Transactional
    public OrderResponse adminUpdateStatus(Long orderId, OrderStatus newStatus, String note) {
        Order order = findOrder(orderId);
        OrderStatus previous = order.getStatus();

        if (previous == newStatus) {
            return checkoutService.toOrderResponse(order);
        }

        order.setStatus(newStatus);
        if (newStatus == OrderStatus.DELIVERED && order.getDeliveredAt() == null) {
            order.setDeliveredAt(LocalDateTime.now());
        }
        if (newStatus == OrderStatus.CANCELLED && !order.isInventoryRestored()
                && (previous == OrderStatus.CONFIRMED || previous == OrderStatus.SHIPPED)) {
            restoreInventory(order, InventoryChangeType.RESTORE_CANCEL,
                    "Restored by admin cancellation of " + order.getOrderNumber());
            order.setInventoryRestored(true);
            order.setCancelledAt(LocalDateTime.now());
            markLatestSuccessfulPaymentRefunded(order);
        }

        checkoutService.recordStatusChange(order, previous.name(), newStatus.name(),
                note != null && !note.isBlank() ? note.trim() : "Updated by admin");
        return checkoutService.toOrderResponse(order);
    }

    @Transactional(readOnly = true)
    public List<ReturnResponse> getAllReturnsForAdmin() {
        return returnRepository.findAllByOrderByRequestedAtDesc()
                .stream()
                .map(ReturnResponse::from)
                .toList();
    }

    @Transactional
    public ReturnResponse adminProcessReturn(Long returnId, boolean approve, String adminNote) {
        ReturnRequestEntity ret = returnRepository.findById(returnId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Return request not found"));

        if (ret.getStatus() != ReturnStatus.REQUESTED) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Return request has already been processed");
        }

        Order order = ret.getOrder();
        ret.setAdminNote(adminNote != null ? adminNote.trim() : null);
        ret.setProcessedAt(LocalDateTime.now());

        if (approve) {
            ret.setStatus(ReturnStatus.REFUNDED);
            order.setStatus(OrderStatus.RETURNED);
            if (!order.isInventoryRestored()) {
                restoreInventory(order, InventoryChangeType.RESTORE_RETURN,
                        "Restored on approved return for " + order.getOrderNumber());
                order.setInventoryRestored(true);
            }
            markLatestSuccessfulPaymentRefunded(order);
            checkoutService.recordStatusChange(
                    order, OrderStatus.RETURN_REQUESTED.name(), OrderStatus.RETURNED.name(),
                    "Return approved and refund issued");
        } else {
            ret.setStatus(ReturnStatus.REJECTED);
            order.setStatus(OrderStatus.DELIVERED);
            checkoutService.recordStatusChange(
                    order, OrderStatus.RETURN_REQUESTED.name(), OrderStatus.DELIVERED.name(),
                    "Return rejected by admin");
        }

        return ReturnResponse.from(ret);
    }

    private void restoreInventory(Order order, InventoryChangeType changeType, String note) {
        List<OrderItem> sortedItems = order.getItems().stream()
                .sorted(Comparator.comparing(item -> item.getProduct().getId()))
                .toList();

        for (OrderItem item : sortedItems) {
            Product locked = productRepository.findByIdForUpdate(item.getProduct().getId())
                    .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Product not found"));
            int newStock = locked.getStockQuantity() + item.getQuantity();
            locked.setStockQuantity(newStock);

            InventoryTransaction tx = new InventoryTransaction();
            tx.setProduct(locked);
            tx.setOrder(order);
            tx.setChangeType(changeType);
            tx.setQuantityDelta(item.getQuantity());
            tx.setStockAfter(newStock);
            tx.setNote(note);
            inventoryTxRepository.save(tx);
        }
    }

    private void markLatestSuccessfulPaymentRefunded(Order order) {
        List<Payment> payments = paymentRepository.findByOrderIdOrderByCreatedAtDesc(order.getId());
        for (Payment p : payments) {
            if (p.getStatus() == PaymentStatus.SUCCESS) {
                p.setStatus(PaymentStatus.REFUNDED);
                break;
            }
        }
    }

    private boolean isCancellable(Order order) {
        return order.getStatus() == OrderStatus.CONFIRMED
                || order.getStatus() == OrderStatus.PENDING_PAYMENT;
    }

    private boolean isReturnEligible(Order order) {
        if (order.getStatus() != OrderStatus.DELIVERED || order.getDeliveredAt() == null) {
            return false;
        }
        return !LocalDateTime.now().isAfter(order.getDeliveredAt().plusDays(RETURN_WINDOW_DAYS));
    }

    private void ensureCanAccess(User user, Order order) {
        boolean isAdmin = user.getRole() == Role.ADMIN;
        boolean isOwner = order.getUser().getId().equals(user.getId());
        if (!isAdmin && !isOwner) {
            throw new ApiException(HttpStatus.FORBIDDEN, "You cannot access another customer's order");
        }
    }

    private User findUser(String email) {
        return userRepository.findByEmailIgnoreCase(email.trim())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "User not found"));
    }

    private Order findOrder(Long id) {
        return orderRepository.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Order not found"));
    }
}
