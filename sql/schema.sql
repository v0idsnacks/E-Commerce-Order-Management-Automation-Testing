-- E-Commerce Order Management System - MySQL 8.0 Schema
-- Run this script to create the database and all tables.

CREATE DATABASE IF NOT EXISTS ecommerce_oms
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;

USE ecommerce_oms;

-- 1. Users
CREATE TABLE IF NOT EXISTS users (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    full_name       VARCHAR(100) NOT NULL,
    email           VARCHAR(150) NOT NULL,
    password_hash   VARCHAR(255) NOT NULL,
    role            ENUM('CUSTOMER', 'ADMIN') NOT NULL DEFAULT 'CUSTOMER',
    enabled         BOOLEAN NOT NULL DEFAULT TRUE,
    created_at      DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT uk_users_email UNIQUE (email)
) ENGINE=InnoDB;

-- 2. Password reset tokens (single-use, expiring)
CREATE TABLE IF NOT EXISTS password_reset_tokens (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id         BIGINT NOT NULL,
    token           VARCHAR(128) NOT NULL,
    expires_at      DATETIME NOT NULL,
    used            BOOLEAN NOT NULL DEFAULT FALSE,
    created_at      DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_reset_token UNIQUE (token),
    CONSTRAINT fk_reset_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    INDEX idx_reset_user (user_id)
) ENGINE=InnoDB;

-- 3. Products
CREATE TABLE IF NOT EXISTS products (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    sku             VARCHAR(64) NOT NULL,
    name            VARCHAR(150) NOT NULL,
    description     TEXT NULL,
    category        VARCHAR(80) NOT NULL,
    price           DECIMAL(12, 2) NOT NULL,
    stock_quantity  INT NOT NULL DEFAULT 0,
    active          BOOLEAN NOT NULL DEFAULT TRUE,
    created_at      DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT uk_products_sku UNIQUE (sku),
    CONSTRAINT chk_products_price CHECK (price > 0),
    CONSTRAINT chk_products_stock CHECK (stock_quantity >= 0),
    INDEX idx_products_category_active (category, active),
    INDEX idx_products_price (price),
    INDEX idx_products_name (name)
) ENGINE=InnoDB;

-- 4. Coupons (10% off up to Rs. 500 by default)
CREATE TABLE IF NOT EXISTS coupons (
    id                  BIGINT AUTO_INCREMENT PRIMARY KEY,
    code                VARCHAR(40) NOT NULL,
    description         VARCHAR(200) NULL,
    discount_percent    DECIMAL(5, 2) NOT NULL DEFAULT 10.00,
    max_discount_amount DECIMAL(12, 2) NOT NULL DEFAULT 500.00,
    min_order_amount    DECIMAL(12, 2) NOT NULL DEFAULT 0.00,
    usage_limit         INT NULL,
    used_count          INT NOT NULL DEFAULT 0,
    valid_from          DATETIME NOT NULL,
    valid_until         DATETIME NOT NULL,
    active              BOOLEAN NOT NULL DEFAULT TRUE,
    created_at          DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_coupons_code UNIQUE (code),
    CONSTRAINT chk_coupons_percent CHECK (discount_percent > 0 AND discount_percent <= 100),
    CONSTRAINT chk_coupons_max_discount CHECK (max_discount_amount >= 0),
    CONSTRAINT chk_coupons_used CHECK (used_count >= 0)
) ENGINE=InnoDB;

-- 5. Shopping carts (one cart per user, at most one coupon)
CREATE TABLE IF NOT EXISTS carts (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id         BIGINT NOT NULL,
    coupon_id       BIGINT NULL,
    created_at      DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT uk_carts_user UNIQUE (user_id),
    CONSTRAINT fk_carts_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT fk_carts_coupon FOREIGN KEY (coupon_id) REFERENCES coupons (id) ON DELETE SET NULL
) ENGINE=InnoDB;

-- 6. Cart items (max 10 units per product)
CREATE TABLE IF NOT EXISTS cart_items (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    cart_id         BIGINT NOT NULL,
    product_id      BIGINT NOT NULL,
    quantity        INT NOT NULL,
    added_at        DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT uk_cart_product UNIQUE (cart_id, product_id),
    CONSTRAINT chk_cart_items_qty CHECK (quantity BETWEEN 1 AND 10),
    CONSTRAINT fk_cart_items_cart FOREIGN KEY (cart_id) REFERENCES carts (id) ON DELETE CASCADE,
    CONSTRAINT fk_cart_items_product FOREIGN KEY (product_id) REFERENCES products (id)
) ENGINE=InnoDB;

-- 7. Wishlist items
CREATE TABLE IF NOT EXISTS wishlist_items (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id         BIGINT NOT NULL,
    product_id      BIGINT NOT NULL,
    created_at      DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_wishlist_user_product UNIQUE (user_id, product_id),
    CONSTRAINT fk_wishlist_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT fk_wishlist_product FOREIGN KEY (product_id) REFERENCES products (id) ON DELETE CASCADE
) ENGINE=InnoDB;

-- 8. Orders
CREATE TABLE IF NOT EXISTS orders (
    id                  BIGINT AUTO_INCREMENT PRIMARY KEY,
    order_number        VARCHAR(40) NOT NULL,
    user_id             BIGINT NOT NULL,
    coupon_id           BIGINT NULL,
    status              ENUM(
                            'PENDING_PAYMENT',
                            'CONFIRMED',
                            'PAYMENT_FAILED',
                            'SHIPPED',
                            'DELIVERED',
                            'CANCELLED',
                            'RETURN_REQUESTED',
                            'RETURNED'
                        ) NOT NULL DEFAULT 'PENDING_PAYMENT',
    subtotal_amount     DECIMAL(12, 2) NOT NULL,
    discount_amount     DECIMAL(12, 2) NOT NULL DEFAULT 0.00,
    delivery_fee        DECIMAL(12, 2) NOT NULL DEFAULT 0.00,
    total_amount        DECIMAL(12, 2) NOT NULL,
    shipping_address    VARCHAR(500) NOT NULL,
    idempotency_key     VARCHAR(100) NULL,
    inventory_restored  BOOLEAN NOT NULL DEFAULT FALSE,
    delivered_at        DATETIME NULL,
    cancelled_at        DATETIME NULL,
    created_at          DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT uk_orders_number UNIQUE (order_number),
    CONSTRAINT uk_orders_idempotency UNIQUE (idempotency_key),
    CONSTRAINT chk_orders_amounts CHECK (
        subtotal_amount >= 0 AND discount_amount >= 0 AND delivery_fee >= 0 AND total_amount >= 0
    ),
    CONSTRAINT fk_orders_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT fk_orders_coupon FOREIGN KEY (coupon_id) REFERENCES coupons (id) ON DELETE SET NULL,
    INDEX idx_orders_user_created (user_id, created_at),
    INDEX idx_orders_status (status)
) ENGINE=InnoDB;

-- 9. Order items (price & name snapshot at purchase time)
CREATE TABLE IF NOT EXISTS order_items (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    order_id        BIGINT NOT NULL,
    product_id      BIGINT NOT NULL,
    product_name    VARCHAR(150) NOT NULL,
    unit_price      DECIMAL(12, 2) NOT NULL,
    quantity        INT NOT NULL,
    line_total      DECIMAL(12, 2) NOT NULL,
    CONSTRAINT chk_order_items_qty CHECK (quantity BETWEEN 1 AND 10),
    CONSTRAINT chk_order_items_price CHECK (unit_price > 0 AND line_total >= 0),
    CONSTRAINT fk_order_items_order FOREIGN KEY (order_id) REFERENCES orders (id) ON DELETE CASCADE,
    CONSTRAINT fk_order_items_product FOREIGN KEY (product_id) REFERENCES products (id),
    INDEX idx_order_items_order (order_id)
) ENGINE=InnoDB;

-- 10. Payments (unique idempotency_key prevents duplicate charges/orders)
CREATE TABLE IF NOT EXISTS payments (
    id                BIGINT AUTO_INCREMENT PRIMARY KEY,
    order_id          BIGINT NOT NULL,
    idempotency_key   VARCHAR(100) NOT NULL,
    transaction_ref   VARCHAR(100) NULL,
    method            ENUM('CARD', 'UPI', 'NET_BANKING', 'COD') NOT NULL DEFAULT 'UPI',
    amount            DECIMAL(12, 2) NOT NULL,
    status            ENUM('PENDING', 'SUCCESS', 'FAILED', 'REFUNDED') NOT NULL DEFAULT 'PENDING',
    failure_reason    VARCHAR(255) NULL,
    paid_at           DATETIME NULL,
    created_at        DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at        DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT uk_payments_idempotency UNIQUE (idempotency_key),
    CONSTRAINT uk_payments_tx_ref UNIQUE (transaction_ref),
    CONSTRAINT chk_payments_amount CHECK (amount >= 0),
    CONSTRAINT fk_payments_order FOREIGN KEY (order_id) REFERENCES orders (id) ON DELETE CASCADE,
    INDEX idx_payments_order (order_id),
    INDEX idx_payments_status (status)
) ENGINE=InnoDB;

-- 11. Returns & refunds (allowed within 7 days of delivery)
CREATE TABLE IF NOT EXISTS returns (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    order_id        BIGINT NOT NULL,
    order_item_id   BIGINT NULL,
    reason          VARCHAR(500) NOT NULL,
    status          ENUM('REQUESTED', 'APPROVED', 'REJECTED', 'REFUNDED') NOT NULL DEFAULT 'REQUESTED',
    refund_amount   DECIMAL(12, 2) NOT NULL DEFAULT 0.00,
    admin_note      VARCHAR(500) NULL,
    requested_at    DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    processed_at    DATETIME NULL,
    CONSTRAINT chk_returns_refund CHECK (refund_amount >= 0),
    CONSTRAINT fk_returns_order FOREIGN KEY (order_id) REFERENCES orders (id) ON DELETE CASCADE,
    CONSTRAINT fk_returns_order_item FOREIGN KEY (order_item_id) REFERENCES order_items (id) ON DELETE SET NULL,
    INDEX idx_returns_order (order_id),
    INDEX idx_returns_status (status)
) ENGINE=InnoDB;

-- 12. Order status history (for tracking timeline)
CREATE TABLE IF NOT EXISTS order_status_history (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    order_id        BIGINT NOT NULL,
    from_status     VARCHAR(30) NULL,
    to_status       VARCHAR(30) NOT NULL,
    note            VARCHAR(255) NULL,
    changed_at      DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_status_hist_order FOREIGN KEY (order_id) REFERENCES orders (id) ON DELETE CASCADE,
    INDEX idx_status_hist_order (order_id)
) ENGINE=InnoDB;

-- 13. Inventory transaction log (for stock consistency audits)
CREATE TABLE IF NOT EXISTS inventory_transactions (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    product_id      BIGINT NOT NULL,
    order_id        BIGINT NULL,
    change_type     ENUM('DEDUCT', 'RESTORE_CANCEL', 'RESTORE_RETURN', 'ADMIN_ADJUST') NOT NULL,
    quantity_delta  INT NOT NULL,
    stock_after     INT NOT NULL,
    note            VARCHAR(255) NULL,
    created_at      DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_inv_tx_product FOREIGN KEY (product_id) REFERENCES products (id),
    CONSTRAINT fk_inv_tx_order FOREIGN KEY (order_id) REFERENCES orders (id) ON DELETE SET NULL,
    INDEX idx_inv_tx_product (product_id),
    INDEX idx_inv_tx_order (order_id)
) ENGINE=InnoDB;
