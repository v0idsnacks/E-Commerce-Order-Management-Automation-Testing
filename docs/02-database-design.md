# Step 2: Database Design (MySQL 8.0)

This schema covers all required modules and enforces business rules directly in MySQL wherever possible.

---

## 1. Entity-Relationship Diagram

```mermaid
erDiagram
    users ||--o{ password_reset_tokens : "requests"
    users ||--o| carts : "owns"
    users ||--o{ wishlist_items : "saves"
    users ||--o{ orders : "places"

    coupons ||--o{ carts : "applied to"
    coupons ||--o{ orders : "used on"

    carts ||--o{ cart_items : "contains"
    products ||--o{ cart_items : "in"
    products ||--o{ wishlist_items : "saved in"

    orders ||--o{ order_items : "contains"
    orders ||--o{ payments : "paid by"
    orders ||--o{ returns : "has"
    orders ||--o{ order_status_history : "tracks"
    orders ||--o{ inventory_transactions : "records"

    products ||--o{ order_items : "ordered as"
    products ||--o{ inventory_transactions : "stock history"
    order_items ||--o{ returns : "returned item"
```

---

## 2. Tables Overview

| Table | Purpose |
|---|---|
| `users` | Registered accounts (`CUSTOMER`, `ADMIN`) with unique email and BCrypt password hash. |
| `password_reset_tokens` | Single-use, expiring tokens for password reset. |
| `products` | Product catalog with SKU, category, price, `stock_quantity`, and soft-delete flag `active`. |
| `coupons` | Discount coupons (default 10% off up to ₹500) with validity window and usage limit. |
| `carts` | One active shopping cart per user, holding at most one `coupon_id`. |
| `cart_items` | Line items inside a cart (`UNIQUE(cart_id, product_id)`, quantity 1–10). |
| `wishlist_items` | Saved products per user (`UNIQUE(user_id, product_id)`). |
| `orders` | Placed orders with server-calculated totals, status, `delivered_at`, and `inventory_restored` flag. |
| `order_items` | Snapshot of product name, unit price, quantity (1–10), and line total at checkout time. |
| `payments` | Simulated payment attempts with unique `idempotency_key` to prevent duplicate orders. |
| `returns` | Return requests (within 7 days of delivery) and refund status. |
| `order_status_history` | Audit trail of every order state transition for tracking. |
| `inventory_transactions` | Audit ledger of stock changes (`DEDUCT`, `RESTORE_CANCEL`, `RESTORE_RETURN`, `ADMIN_ADJUST`). |

---

## 3. How Constraints Enforce Business Rules

| Rule | Database Enforcement |
|---|---|
| **BR-01** Unique email | `users.email` has `UNIQUE` constraint `uk_users_email`. |
| **BR-03** No negative stock | `products.stock_quantity` has `CHECK (stock_quantity >= 0)`. |
| **BR-04** Max 10 units per product | `cart_items.quantity` and `order_items.quantity` have `CHECK (quantity BETWEEN 1 AND 10)`. |
| **BR-07** Coupon 10% up to ₹500 | `coupons.discount_percent` and `coupons.max_discount_amount` store the rule values cleanly. |
| **BR-08** One coupon per order | `carts.coupon_id` and `orders.coupon_id` are single nullable foreign keys. |
| **BR-10** Idempotent payments | `payments.idempotency_key` and `orders.order_number` have `UNIQUE` constraints. |
| **BR-11** Restore stock once | `orders.inventory_restored` (`BOOLEAN`) + unique/transactional guard inside cancellation service. |
| **BR-12** 7-day return window | `orders.delivered_at` records the exact delivery timestamp; `returns.requested_at` is compared against it. |
| **BR-15** No overselling | Checkout locks `products` rows with `SELECT ... FOR UPDATE` in ascending `id` order; `CHECK (stock_quantity >= 0)` acts as a final safety net. |

---

## 4. Files Created

- [schema.sql](../sql/schema.sql) — Full MySQL 8.0 DDL script (creates the database and all 13 tables).
- [seed.sql](../sql/seed.sql) — Sample categories/products, coupons, and stock setup for testing (including a 10-unit product for the concurrency challenge).
