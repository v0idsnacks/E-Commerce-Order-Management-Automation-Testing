# Step 1: Functional Requirements & Business Rules

This document translates [README.md](../README.md) into testable functional requirements, business rules, and key architectural safeguards for the E-Commerce Order Management System.

---

## 1. User Roles

| Role | Access |
|---|---|
| **Guest** | Browse, search, filter, sort, and paginate products; register; log in; request password reset. |
| **Customer** (`CUSTOMER`) | All guest actions plus cart, wishlist, coupons, checkout, simulated payment, own orders, cancellation, tracking, and returns. |
| **Administrator** (`ADMIN`) | Manage products and coupons, view all orders and update statuses (ship/deliver), approve/reject returns, and view dashboard reports. |

---

## 2. Functional Requirements

### FR-1: User Management
- **FR-1.1 Registration**: Users register with name, unique email, and password (min 8 chars). Passwords are stored as BCrypt hashes.
- **FR-1.2 Login / Logout**: Users authenticate with email and password. Sessions/auth state are cleared on logout.
- **FR-1.3 Password Reset**: Users can request a password reset token and set a new password (min 8 chars). Tokens are single-use and expire.

### FR-2: Products & Discovery
- **FR-2.1 Admin Product Management**: Admins can create, update, and soft-delete (deactivate) products with SKU, name, description, category, price, and stock quantity.
- **FR-2.2 Product Display**: Customers and guests can view the catalog and product detail pages (showing stock availability).
- **FR-2.3 Search, Filter, Sort, Pagination**: Support keyword search, category filter, price range (`minPrice`–`maxPrice`), sorting (price asc/desc, name, newest), and paginated results (`page`, `size`).

### FR-3: Cart, Wishlist & Coupons
- **FR-3.1 Shopping Cart**: Customers can add items, update quantities, remove items, and clear the cart. Totals are recalculated server-side.
- **FR-3.2 Wishlist**: Customers can save/remove products from their wishlist and move items to the cart.
- **FR-3.3 Coupons**: Customers can apply or remove a single valid coupon code on their cart before checkout.

### FR-4: Checkout, Payment & Inventory
- **FR-4.1 Checkout**: Creates an order from the customer's cart after re-validating stock, max quantity per item, coupon validity, subtotal, discount, and delivery fee.
- **FR-4.2 Simulated Payment**: Supports three simulated outcomes: `SUCCESS`, `FAILURE`, and `PENDING`.
- **FR-4.3 Idempotency**: Payment requests/callbacks accept a unique `idempotencyKey` (or transaction reference) so retries never create duplicate orders or double-deduct stock.
- **FR-4.4 Inventory Updates**: Stock is decremented atomically inside a database transaction using pessimistic locking (`SELECT ... FOR UPDATE`) to prevent overselling.

### FR-5: Orders, Cancellation, Tracking, Returns & Refunds
- **FR-5.1 Order History & Details**: Customers can view only their own orders (`403 Forbidden` for any other customer's order).
- **FR-5.2 Order Tracking**: Orders move through defined states:
  `PENDING_PAYMENT` → `CONFIRMED` → `SHIPPED` → `DELIVERED`
  (plus `PAYMENT_FAILED`, `CANCELLED`, `RETURN_REQUESTED`, `RETURNED`).
- **FR-5.3 Cancellation**: Customers can cancel an order while it is `CONFIRMED` (or `PENDING_PAYMENT`). Stock is restored **exactly once**.
- **FR-5.4 Returns & Refunds**: Customers can request a return within 7 days of `DELIVERED` timestamp. Admins approve/reject; approved returns trigger a simulated refund and optionally restore stock.

### FR-6: Admin Dashboard & Reports
- **FR-6.1 Sales Report**: Total revenue, discount given, delivery fees, and order count over a period.
- **FR-6.2 Order Report**: Breakdown of orders by status.
- **FR-6.3 Inventory Report**: Low-stock and out-of-stock products.

---

## 3. Business Rules Matrix

| ID | Rule (from README.md) | Enforcement Layer |
|---|---|---|
| **BR-01** | Email addresses must be unique. | DB `UNIQUE` constraint + Service check (`409 Conflict`). |
| **BR-02** | Passwords need at least 8 characters. | Bean Validation (`@Size(min = 8)`) + Service check (`400 Bad Request`). |
| **BR-03** | Customer cannot buy more than available stock. | Service check inside transaction with pessimistic lock. |
| **BR-04** | Maximum 10 units of a product per order. | Cart & Checkout validation (`max = 10`). |
| **BR-05** | Orders above ₹2,000 get free delivery. | Server-side pricing calculation (`subtotal > 2000` → ₹0). |
| **BR-06** | Orders of ₹2,000 or below pay ₹100 delivery. | Server-side pricing calculation (`subtotal <= 2000` → ₹100). |
| **BR-07** | A coupon gives 10% off, up to ₹500. | Server-side calculation: `min(subtotal * 0.10, 500.00)`. |
| **BR-08** | Only one coupon per order. | Cart & Order hold at most one `coupon_id` FK. |
| **BR-09** | Failed payments must not create confirmed orders. | Failed payment sets order to `PAYMENT_FAILED`; never `CONFIRMED`, no stock permanently deducted. |
| **BR-10** | Repeated payment callbacks must not create duplicate orders. | DB `UNIQUE` constraint on `idempotency_key` / `transaction_ref` + idempotent service logic. |
| **BR-11** | Cancellation must restore inventory exactly once. | Conditional status transition + `inventory_restored` flag inside a DB transaction. |
| **BR-12** | Returns are allowed within 7 days of delivery. | Service checks `deliveredAt != null` and `now <= deliveredAt + 7 days`. |
| **BR-13** | A customer cannot access another customer's orders. | Ownership check comparing `order.user.id == currentUser.id` (unless `ADMIN`). |
| **BR-14** | Only administrators can modify products. | Spring Security role check (`hasRole('ADMIN')`). |
| **BR-15** | No overselling during simultaneous purchases. | `@Transactional` + `PESSIMISTIC_WRITE` lock on `products` rows ordered by `product_id`. |

---

## 4. Non-Functional & Testing Alignment

- **Price Calculation Rule**: Use `BigDecimal` (never `double`/`float`) for all money fields.
  - `finalAmount = subtotal - discountAmount + deliveryFee`
  - Free delivery rule (BR-05 / BR-06) is evaluated on `subtotal` (before discount) and documented consistently across UI and API.
- **Stable Selenium Locators**: Every web page form input, button, link, and error banner will have a clear, stable `id` attribute (e.g., `id="login-email"`, `id="checkout-btn"`, `id="order-status"`).
- **Concurrency Challenge**: Ordering product locks by ascending `product_id` prevents deadlocks when 100 concurrent customers purchase the same 10-unit product.
