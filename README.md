# E-Commerce Order Management: Automation Testing

End-to-end automation testing of an e-commerce and order management system (Capstone Project 1).

**Status:** Planning. No code yet.

## Problem Statement

An e-commerce company is launching an online shopping platform. It has identified risks of incorrect price calculations, duplicate orders, payment failures, inventory inconsistencies and simultaneous purchases. This project builds a functional prototype and an automated testing framework to check functionality, reliability, performance and data consistency.

## Planned Tech Stack

| Area | Tool |
|---|---|
| Application | Java, Spring Boot |
| Database | MySQL |
| UI testing | Selenium WebDriver |
| Test runner | TestNG |
| API testing | REST Assured |
| Database testing | JDBC |
| Performance testing | Apache JMeter |
| Build | Maven |

## Modules

- User management: registration, login, logout, password reset
- Products: add, update, delete, display
- Search: search, filter, sort, pagination
- Shopping cart and wishlist
- Discount coupons
- Checkout and simulated payment (success, failure, pending)
- Orders: placement, cancellation, tracking
- Inventory: automatic stock adjustment
- Returns and refunds
- Admin dashboard: sales, order and inventory reports

## Business Rules

1. Email addresses must be unique.
2. Passwords need at least 8 characters.
3. A customer cannot buy more than the available stock.
4. Maximum 10 units of a product per order.
5. Orders above ₹2,000 get free delivery.
6. Orders of ₹2,000 or below pay ₹100 delivery.
7. A coupon gives 10% off, up to ₹500.
8. Only one coupon per order.
9. Failed payments must not create confirmed orders.
10. Repeated payment callbacks must not create duplicate orders.
11. Cancellation must restore inventory exactly once.
12. Returns are allowed within 7 days of delivery.
13. A customer cannot access another customer's orders.
14. Only administrators can modify products.
15. No overselling during simultaneous purchases.

## Key Challenge

100 customers try to buy a product with only 10 units in stock. Valid orders must succeed, the rest must be handled properly, and inventory must stay consistent.

## Testing Targets

| Category | Minimum test cases |
|---|---|
| Functional | 35 |
| Negative | 20 |
| Boundary value | 15 |
| API | 20 |
| Database | 15 |
| Integration | 10 |
| Performance | 5 |
| **Total** | **120** |

## Roadmap

- [ ] Database design
- [ ] Spring Boot prototype
- [ ] Test case document
- [ ] API and database tests
- [ ] Selenium UI tests
- [ ] Concurrency and performance tests
- [ ] Test report
