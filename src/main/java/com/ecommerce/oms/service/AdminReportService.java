package com.ecommerce.oms.service;

import com.ecommerce.oms.dto.AdminDashboardResponse;
import com.ecommerce.oms.dto.InventoryReportItem;
import com.ecommerce.oms.dto.SalesReportResponse;
import com.ecommerce.oms.entity.Order;
import com.ecommerce.oms.entity.OrderStatus;
import com.ecommerce.oms.entity.Product;
import com.ecommerce.oms.entity.ReturnStatus;
import com.ecommerce.oms.repository.OrderRepository;
import com.ecommerce.oms.repository.ProductRepository;
import com.ecommerce.oms.repository.ReturnRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AdminReportService {

    public static final int LOW_STOCK_THRESHOLD = 10;

    private static final Set<OrderStatus> REVENUE_STATUSES = EnumSet.of(
            OrderStatus.CONFIRMED,
            OrderStatus.SHIPPED,
            OrderStatus.DELIVERED,
            OrderStatus.RETURN_REQUESTED
    );

    private final OrderRepository orderRepository;
    private final ProductRepository productRepository;
    private final ReturnRepository returnRepository;

    public AdminReportService(
            OrderRepository orderRepository,
            ProductRepository productRepository,
            ReturnRepository returnRepository) {
        this.orderRepository = orderRepository;
        this.productRepository = productRepository;
        this.returnRepository = returnRepository;
    }

    @Transactional(readOnly = true)
    public SalesReportResponse getSalesReport() {
        List<Order> orders = orderRepository.findAll();

        Map<String, Long> byStatus = new LinkedHashMap<>();
        for (OrderStatus status : OrderStatus.values()) {
            byStatus.put(status.name(), 0L);
        }

        long revenueOrders = 0;
        BigDecimal totalRevenue = BigDecimal.ZERO;
        BigDecimal totalDiscounts = BigDecimal.ZERO;
        BigDecimal totalDeliveryFees = BigDecimal.ZERO;

        for (Order order : orders) {
            String key = order.getStatus().name();
            byStatus.put(key, byStatus.getOrDefault(key, 0L) + 1);

            if (REVENUE_STATUSES.contains(order.getStatus())) {
                revenueOrders++;
                totalRevenue = totalRevenue.add(order.getTotalAmount());
                totalDiscounts = totalDiscounts.add(order.getDiscountAmount());
                totalDeliveryFees = totalDeliveryFees.add(order.getDeliveryFee());
            }
        }

        return new SalesReportResponse(
                orders.size(),
                revenueOrders,
                totalRevenue.setScale(2, RoundingMode.HALF_UP),
                totalDiscounts.setScale(2, RoundingMode.HALF_UP),
                totalDeliveryFees.setScale(2, RoundingMode.HALF_UP),
                byStatus
        );
    }

    @Transactional(readOnly = true)
    public List<InventoryReportItem> getInventoryReport(boolean attentionOnly) {
        return productRepository.findAll().stream()
                .filter(Product::isActive)
                .filter(p -> !attentionOnly || p.getStockQuantity() <= LOW_STOCK_THRESHOLD)
                .sorted(Comparator.comparingInt(Product::getStockQuantity))
                .map(p -> new InventoryReportItem(
                        p.getId(),
                        p.getSku(),
                        p.getName(),
                        p.getCategory(),
                        p.getPrice(),
                        p.getStockQuantity(),
                        resolveStockState(p.getStockQuantity())
                ))
                .toList();
    }

    @Transactional(readOnly = true)
    public AdminDashboardResponse getDashboard() {
        SalesReportResponse sales = getSalesReport();
        List<InventoryReportItem> allInventory = getInventoryReport(false);

        long outOfStock = allInventory.stream().filter(i -> i.stockQuantity() == 0).count();
        long lowStock = allInventory.stream()
                .filter(i -> i.stockQuantity() > 0 && i.stockQuantity() <= LOW_STOCK_THRESHOLD)
                .count();
        long pendingReturns = returnRepository.findAllByOrderByRequestedAtDesc().stream()
                .filter(r -> r.getStatus() == ReturnStatus.REQUESTED)
                .count();

        List<InventoryReportItem> attention = allInventory.stream()
                .filter(i -> i.stockQuantity() <= LOW_STOCK_THRESHOLD)
                .toList();

        return new AdminDashboardResponse(
                sales,
                allInventory.size(),
                lowStock,
                outOfStock,
                pendingReturns,
                attention
        );
    }

    private String resolveStockState(int qty) {
        if (qty == 0) {
            return "OUT_OF_STOCK";
        }
        if (qty <= LOW_STOCK_THRESHOLD) {
            return "LOW_STOCK";
        }
        return "HEALTHY";
    }
}
