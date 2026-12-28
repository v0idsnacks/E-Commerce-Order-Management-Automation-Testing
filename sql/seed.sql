-- Sample seed data for local development and automation testing.
-- User accounts will be seeded by Spring Boot with proper BCrypt hashes in Step 3.

USE ecommerce_oms;

INSERT INTO products (sku, name, description, category, price, stock_quantity, active)
VALUES
    ('ELEC-001', 'Wireless Mouse', 'Ergonomic 2.4GHz wireless mouse', 'Electronics', 799.00, 50, TRUE),
    ('ELEC-002', 'Mechanical Keyboard', 'Compact tactile mechanical keyboard', 'Electronics', 2499.00, 25, TRUE),
    ('ELEC-003', 'USB-C Hub', '7-in-1 aluminum USB-C adapter', 'Electronics', 1499.00, 30, TRUE),
    -- Limited stock product for the 100-user concurrency challenge (10 units)
    ('ELEC-004', 'Noise Cancelling Earbuds', 'Limited stock item for concurrency test', 'Electronics', 2999.00, 10, TRUE),
    ('BOOK-001', 'Clean Code', 'Handbook of agile software craftsmanship', 'Books', 650.00, 40, TRUE),
    ('BOOK-002', 'Effective Java', 'Best practices for the Java platform', 'Books', 850.00, 35, TRUE),
    ('HOME-001', 'Stainless Steel Bottle', '1L insulated water bottle', 'Home', 499.00, 60, TRUE),
    ('HOME-002', 'LED Desk Lamp', 'Adjustable brightness study lamp', 'Home', 1299.00, 0, TRUE)
ON DUPLICATE KEY UPDATE sku = VALUES(sku);

INSERT INTO coupons (code, description, discount_percent, max_discount_amount, min_order_amount, usage_limit, valid_from, valid_until, active)
VALUES
    ('SAVE10', '10% off up to Rs. 500', 10.00, 500.00, 0.00, 1000, NOW() - INTERVAL 1 DAY, NOW() + INTERVAL 365 DAY, TRUE),
    ('WELCOME10', 'Welcome coupon: 10% off up to Rs. 500', 10.00, 500.00, 500.00, 500, NOW() - INTERVAL 1 DAY, NOW() + INTERVAL 365 DAY, TRUE),
    ('EXPIRED10', 'Expired coupon for negative testing', 10.00, 500.00, 0.00, 100, NOW() - INTERVAL 30 DAY, NOW() - INTERVAL 1 DAY, TRUE)
ON DUPLICATE KEY UPDATE code = VALUES(code);
