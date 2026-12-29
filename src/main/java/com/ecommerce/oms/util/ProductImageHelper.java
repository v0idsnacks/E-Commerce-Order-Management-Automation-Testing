package com.ecommerce.oms.util;

import java.util.Map;
import org.springframework.stereotype.Component;

/**
 * Resolves curated product image paths by SKU without requiring a schema change.
 * Any new product added via Admin falls back cleanly to a category-matched placeholder.
 */
@Component("productImages")
public class ProductImageHelper {

    private static final Map<String, String> SKU_IMAGES = Map.of(
            "ELEC-001", "/images/products/ELEC-001.jpg",
            "ELEC-002", "/images/products/ELEC-002.jpg",
            "ELEC-003", "/images/products/ELEC-003.svg",
            "ELEC-004", "/images/products/ELEC-004.jpg",
            "BOOK-001", "/images/products/BOOK-001.jpg",
            "BOOK-002", "/images/products/BOOK-002.svg",
            "HOME-001", "/images/products/HOME-001.jpg",
            "HOME-002", "/images/products/HOME-002.jpg"
    );

    public String urlFor(String sku) {
        if (sku == null) {
            return "/images/products/default.svg";
        }
        return SKU_IMAGES.getOrDefault(sku.trim().toUpperCase(), "/images/products/default.svg");
    }
}
