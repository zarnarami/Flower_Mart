-- ============================================================================
-- Flower Mart MySQL Database Schema (flower_mart_db)
-- Functionalities 1-25 Schema Definition
-- Security rules:
--   * Passwords stored strictly as salted SHA-256 hashes (password_hash).
--   * No sensitive payment card/CVV/PIN credentials stored in payments table.
-- ============================================================================

CREATE DATABASE IF NOT EXISTS flower_mart_db
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;

USE flower_mart_db;

-- 1. Users
CREATE TABLE IF NOT EXISTS users (
  user_id INT AUTO_INCREMENT PRIMARY KEY,
  name VARCHAR(120) NOT NULL,
  email VARCHAR(160) NOT NULL UNIQUE,
  phone VARCHAR(20) NOT NULL,
  password_hash VARCHAR(255) NOT NULL,
  role VARCHAR(20) NOT NULL DEFAULT 'USER',
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
);

-- 2. Admins
CREATE TABLE IF NOT EXISTS admins (
  admin_id VARCHAR(20) PRIMARY KEY,
  username VARCHAR(120) NOT NULL,
  email VARCHAR(160) NOT NULL UNIQUE,
  password_hash VARCHAR(255) NOT NULL,
  role VARCHAR(20) NOT NULL DEFAULT 'ADMIN',
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- 3. Categories
CREATE TABLE IF NOT EXISTS categories (
  category_id VARCHAR(20) PRIMARY KEY,
  name VARCHAR(100) NOT NULL UNIQUE,
  description VARCHAR(255) NOT NULL DEFAULT '',
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- 4. Flowers
CREATE TABLE IF NOT EXISTS flowers (
  flower_id VARCHAR(20) PRIMARY KEY,
  name VARCHAR(120) NOT NULL UNIQUE,
  description VARCHAR(500) NOT NULL,
  image_path VARCHAR(255) NOT NULL,
  category_id VARCHAR(20) NULL,
  price DECIMAL(10,2) NOT NULL CHECK (price > 0),
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  CONSTRAINT fk_flowers_category
    FOREIGN KEY (category_id) REFERENCES categories(category_id)
    ON DELETE SET NULL
    ON UPDATE CASCADE
);

-- 5. Flower Stock
CREATE TABLE IF NOT EXISTS flower_stock (
  flower_id VARCHAR(20) PRIMARY KEY,
  stock_quantity INT NOT NULL DEFAULT 0 CHECK (stock_quantity >= 0),
  stock_status VARCHAR(20) NOT NULL DEFAULT 'Out of Stock',
  updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  CONSTRAINT fk_stock_flower
    FOREIGN KEY (flower_id) REFERENCES flowers(flower_id)
    ON DELETE CASCADE
    ON UPDATE CASCADE
);

-- 6. Shopping Cart
CREATE TABLE IF NOT EXISTS cart (
  cart_id INT AUTO_INCREMENT PRIMARY KEY,
  user_id INT NOT NULL,
  flower_id VARCHAR(20) NOT NULL,
  bouquet_id VARCHAR(30) NOT NULL DEFAULT '',
  quantity INT NOT NULL CHECK (quantity > 0),
  custom_bouquet_data TEXT NULL,
  added_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uq_cart_user_flower_bq (user_id, flower_id, bouquet_id),
  CONSTRAINT fk_cart_user
    FOREIGN KEY (user_id) REFERENCES users(user_id)
    ON DELETE CASCADE,
  CONSTRAINT fk_cart_flower
    FOREIGN KEY (flower_id) REFERENCES flowers(flower_id)
    ON DELETE CASCADE
);

-- 7. Wishlist
CREATE TABLE IF NOT EXISTS wishlist (
  wishlist_id INT AUTO_INCREMENT PRIMARY KEY,
  user_id INT NOT NULL,
  flower_id VARCHAR(20) NOT NULL,
  added_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uq_wishlist_user_flower (user_id, flower_id),
  CONSTRAINT fk_wishlist_user
    FOREIGN KEY (user_id) REFERENCES users(user_id)
    ON DELETE CASCADE,
  CONSTRAINT fk_wishlist_flower
    FOREIGN KEY (flower_id) REFERENCES flowers(flower_id)
    ON DELETE CASCADE
);

-- 8. Customer Addresses
CREATE TABLE IF NOT EXISTS addresses (
  address_id VARCHAR(25) PRIMARY KEY,
  user_id INT NOT NULL,
  full_name VARCHAR(120) NOT NULL,
  phone VARCHAR(20) NOT NULL,
  street_address VARCHAR(255) NOT NULL,
  landmark VARCHAR(160) NOT NULL DEFAULT '',
  city VARCHAR(80) NOT NULL,
  state VARCHAR(80) NOT NULL,
  pincode VARCHAR(12) NOT NULL,
  address_type VARCHAR(30) NOT NULL DEFAULT 'Home',
  is_default TINYINT(1) NOT NULL DEFAULT 0,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_address_user
    FOREIGN KEY (user_id) REFERENCES users(user_id)
    ON DELETE CASCADE
);

-- 9. Coupons
CREATE TABLE IF NOT EXISTS coupons (
  coupon_id VARCHAR(20) PRIMARY KEY,
  code VARCHAR(40) NOT NULL UNIQUE,
  discount_type VARCHAR(20) NOT NULL,
  discount_value DECIMAL(10,2) NOT NULL CHECK (discount_value > 0),
  min_order_amount DECIMAL(10,2) NOT NULL DEFAULT 0.00,
  expiry_date DATE NOT NULL,
  is_active TINYINT(1) NOT NULL DEFAULT 1,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- 10. Orders
CREATE TABLE IF NOT EXISTS orders (
  order_id VARCHAR(30) PRIMARY KEY,
  user_id INT NOT NULL,
  address_id VARCHAR(25) NULL,
  delivery_address TEXT NOT NULL,
  coupon_code VARCHAR(40) NULL,
  subtotal DECIMAL(10,2) NOT NULL,
  discount_amount DECIMAL(10,2) NOT NULL DEFAULT 0.00,
  bouquet_addon_charges DECIMAL(10,2) NOT NULL DEFAULT 0.00,
  total_amount DECIMAL(10,2) NOT NULL,
  bouquet_details TEXT NULL,
  invoice_number VARCHAR(35) NOT NULL UNIQUE,
  order_status VARCHAR(30) NOT NULL DEFAULT 'PLACED',
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  CONSTRAINT fk_orders_user
    FOREIGN KEY (user_id) REFERENCES users(user_id)
    ON DELETE RESTRICT,
  CONSTRAINT fk_orders_address
    FOREIGN KEY (address_id) REFERENCES addresses(address_id)
    ON DELETE SET NULL
);

-- 11. Order Items
CREATE TABLE IF NOT EXISTS order_items (
  order_item_id INT AUTO_INCREMENT PRIMARY KEY,
  order_id VARCHAR(30) NOT NULL,
  flower_id VARCHAR(20) NOT NULL,
  flower_name VARCHAR(120) NOT NULL,
  quantity INT NOT NULL CHECK (quantity > 0),
  unit_price DECIMAL(10,2) NOT NULL,
  line_total DECIMAL(10,2) NOT NULL,
  CONSTRAINT fk_order_items_order
    FOREIGN KEY (order_id) REFERENCES orders(order_id)
    ON DELETE CASCADE,
  CONSTRAINT fk_order_items_flower
    FOREIGN KEY (flower_id) REFERENCES flowers(flower_id)
    ON DELETE RESTRICT
);

-- 12. Payments (No sensitive card/CVV/PIN data stored)
CREATE TABLE IF NOT EXISTS payments (
  payment_id VARCHAR(30) PRIMARY KEY,
  order_id VARCHAR(30) NOT NULL UNIQUE,
  user_id INT NOT NULL,
  payment_method VARCHAR(30) NOT NULL DEFAULT 'COD',
  amount DECIMAL(10,2) NOT NULL,
  payment_status VARCHAR(25) NOT NULL DEFAULT 'PENDING',
  transaction_ref VARCHAR(64) NOT NULL,
  payment_note VARCHAR(255) NOT NULL DEFAULT '',
  paid_at TIMESTAMP NULL,
  updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  CONSTRAINT fk_payments_order
    FOREIGN KEY (order_id) REFERENCES orders(order_id)
    ON DELETE CASCADE,
  CONSTRAINT fk_payments_user
    FOREIGN KEY (user_id) REFERENCES users(user_id)
    ON DELETE RESTRICT
);

-- 13. Customer Reviews
CREATE TABLE IF NOT EXISTS reviews (
  review_id VARCHAR(25) PRIMARY KEY,
  flower_id VARCHAR(20) NOT NULL,
  user_id INT NOT NULL,
  customer_name VARCHAR(120) NOT NULL,
  rating INT NOT NULL CHECK (rating BETWEEN 1 AND 5),
  comment TEXT NOT NULL,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_reviews_flower
    FOREIGN KEY (flower_id) REFERENCES flowers(flower_id)
    ON DELETE CASCADE,
  CONSTRAINT fk_reviews_user
    FOREIGN KEY (user_id) REFERENCES users(user_id)
    ON DELETE CASCADE
);

-- 14. Contact Messages
CREATE TABLE IF NOT EXISTS contact_messages (
  message_id VARCHAR(25) PRIMARY KEY,
  name VARCHAR(120) NOT NULL,
  email VARCHAR(160) NOT NULL,
  subject VARCHAR(200) NOT NULL,
  message TEXT NOT NULL,
  status VARCHAR(25) NOT NULL DEFAULT 'NEW',
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- 15. Email Notifications
CREATE TABLE IF NOT EXISTS notifications (
  notification_id VARCHAR(30) PRIMARY KEY,
  order_id VARCHAR(30) NULL,
  recipient_email VARCHAR(160) NOT NULL,
  event_type VARCHAR(40) NOT NULL,
  subject VARCHAR(200) NOT NULL,
  body TEXT NOT NULL,
  delivery_mode VARCHAR(30) NOT NULL DEFAULT 'LOG_AND_IN_MEMORY',
  status VARCHAR(25) NOT NULL DEFAULT 'SENT',
  sent_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_notifications_order
    FOREIGN KEY (order_id) REFERENCES orders(order_id)
    ON DELETE SET NULL
);
