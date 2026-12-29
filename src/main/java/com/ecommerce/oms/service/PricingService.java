package com.ecommerce.oms.service;

import com.ecommerce.oms.entity.Coupon;
import java.math.BigDecimal;
import java.math.RoundingMode;
import org.springframework.stereotype.Service;

/**
 * Single source of truth for order pricing rules (BR-05, BR-06, BR-07).
 * Shared by CartService and Checkout/OrderService to keep totals consistent.
 */
@Service
public class PricingService {

    public static final BigDecimal FREE_DELIVERY_THRESHOLD = new BigDecimal("2000.00");
    public static final BigDecimal STANDARD_DELIVERY_FEE = new BigDecimal("100.00");
    private static final BigDecimal ONE_HUNDRED = new BigDecimal("100");

    public BigDecimal calculateDeliveryFee(BigDecimal subtotal) {
        if (subtotal == null || subtotal.compareTo(BigDecimal.ZERO) <= 0) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        // BR-05 & BR-06: strictly above Rs. 2,000 gets free delivery; <= 2,000 pays Rs. 100.
        if (subtotal.compareTo(FREE_DELIVERY_THRESHOLD) > 0) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        return STANDARD_DELIVERY_FEE;
    }

    public BigDecimal calculateDiscount(BigDecimal subtotal, Coupon coupon) {
        if (subtotal == null || subtotal.compareTo(BigDecimal.ZERO) <= 0 || coupon == null) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        if (!coupon.isCurrentlyValid() || subtotal.compareTo(coupon.getMinOrderAmount()) < 0) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        // BR-07: percentage off capped at maxDiscountAmount (e.g., 10% up to Rs. 500).
        BigDecimal rawDiscount = subtotal
                .multiply(coupon.getDiscountPercent())
                .divide(ONE_HUNDRED, 2, RoundingMode.HALF_UP);
        return rawDiscount.min(coupon.getMaxDiscountAmount()).setScale(2, RoundingMode.HALF_UP);
    }

    public BigDecimal calculateFinalTotal(
            BigDecimal subtotal, BigDecimal discount, BigDecimal deliveryFee) {
        BigDecimal total = subtotal.subtract(discount).add(deliveryFee);
        return total.max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);
    }
}
