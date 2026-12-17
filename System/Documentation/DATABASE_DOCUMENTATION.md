# Flower Mart — MySQL Database Documentation (`flower_mart_db`)

**Schema Script:** `Backend/Database/database.sql`  
**JDBC Classes:** `Backend/Database/DatabaseConnection.java`, `DatabaseInitializer.java`, `DatabaseManager.java`  
**Driver:** `System/lib/mysql-connector-j-9.1.0.jar` (`com.mysql.cj.jdbc.Driver`)  
**Private Config:** `System/config/db.properties` (excluded from Git via `.gitignore`)

---

## 1. Entity Overview (15 Relational Tables)

1. **`users`** — `user_id` (PK, `AUTO_INCREMENT`), `name`, `email` (`UNIQUE`), `phone`, `password_hash` (`PBKDF2WithHmacSHA256`), `role`, timestamps.
2. **`admins`** — `admin_id` (PK), `username`, `email` (`UNIQUE`), `password_hash` (`PBKDF2WithHmacSHA256`), `role`, `created_at`.
3. **`categories`** — `category_id` (PK), `name` (`UNIQUE`), `description`, `created_at`.
4. **`flowers`** — `flower_id` (PK), `name` (`UNIQUE`), `description`, `image_path`, `category_id` (`FK -> categories`, `ON DELETE SET NULL ON UPDATE CASCADE`), `price` (`CHECK price > 0`), timestamps.
5. **`flower_stock`** — `flower_id` (PK & `FK -> flowers`, `ON DELETE CASCADE ON UPDATE CASCADE`), `stock_quantity` (`CHECK stock_quantity >= 0`), `stock_status` (`In Stock` / `Out of Stock`), `updated_at`.
6. **`cart`** — `cart_id` (PK, `AUTO_INCREMENT`), `user_id` (`FK -> users`), `flower_id` (`FK -> flowers`), `bouquet_id`, `quantity` (`CHECK quantity > 0`), `custom_bouquet_data` (persists customized bouquet options across restarts), `UNIQUE KEY (user_id, flower_id, bouquet_id)`.
7. **`wishlist`** — `wishlist_id` (PK, `AUTO_INCREMENT`), `user_id` (`FK -> users`), `flower_id` (`FK -> flowers`), `added_at`, `UNIQUE KEY (user_id, flower_id)`.
8. **`addresses`** — `address_id` (PK), `user_id` (`FK -> users`), `full_name`, `phone`, `street_address`, `landmark`, `city`, `state`, `pincode`, `address_type`, `is_default`, `created_at`.
9. **`coupons`** — `coupon_id` (PK), `code` (`UNIQUE`), `discount_type`, `discount_value` (`CHECK discount_value > 0`), `min_order_amount`, `expiry_date`, `is_active`, `created_at`.
10. **`orders`** — `order_id` (PK), `user_id` (`FK -> users`, `ON DELETE RESTRICT`), `address_id` (`FK -> addresses`, `ON DELETE SET NULL`), `delivery_address`, `coupon_code`, `subtotal`, `discount_amount`, `bouquet_addon_charges`, `total_amount`, `bouquet_details`, `invoice_number` (`UNIQUE`), `order_status`, timestamps.
11. **`order_items`** — `order_item_id` (PK, `AUTO_INCREMENT`), `order_id` (`FK -> orders`, `ON DELETE CASCADE`), `flower_id` (`FK -> flowers`, `ON DELETE RESTRICT`), `flower_name`, `quantity` (`CHECK quantity > 0`), `unit_price`, `line_total`.
12. **`payments`** — `payment_id` (PK), `order_id` (`UNIQUE`, `FK -> orders`, `ON DELETE CASCADE`), `user_id` (`FK -> users`), `payment_method` (`COD` / `RAZORPAY` / `ONLINE_FUTURE`), `amount`, `payment_status`, `transaction_ref`, `payment_note`, `paid_at`, `updated_at`. *(No card numbers or CVV stored.)*
13. **`reviews`** — `review_id` (PK), `flower_id` (`FK -> flowers`, `ON DELETE CASCADE`), `user_id` (`FK -> users`, `ON DELETE CASCADE`), `customer_name`, `rating` (`CHECK rating BETWEEN 1 AND 5`), `comment`, `created_at`.
14. **`contact_messages`** — `message_id` (PK), `name`, `email`, `subject`, `message`, `status`, `created_at`.
15. **`notifications`** — `notification_id` (PK), `order_id` (`FK -> orders`, `ON DELETE SET NULL`), `recipient_email`, `event_type`, `subject`, `body`, `delivery_mode`, `status`, `sent_at`.

---

## 2. ACID JDBC Transactions & Startup Hydration

- **Order Placement (`savePlacedOrderTransaction`):** Runs with `conn.setAutoCommit(false)` to insert `orders`, decrement `flower_stock` atomically (`WHERE stock_quantity >= ?`, throwing rollback if insufficient), insert `order_items`, create `payments`, and clear `cart`. Rolls back completely if any step fails.
- **Order Cancellation (`cancelOrderTransaction`):** Updates `orders.order_status = 'CANCELLED'`, restores `flower_stock`, and updates `payments.payment_status` inside one transaction.
- **Online Payment Confirmation (`completeVerifiedPaymentTransaction`):** Updates `payments` (`PAID`, `transaction_ref`, `paid_at`) and `orders` (`CONFIRMED`) atomically only after HMAC-SHA256 verification.
- **Startup Hydration (`Main.java`):** When MySQL connects on startup, `UserService.hydrateFromDatabase()`, `FlowerService.hydrateFromDatabase()`, `EmailService.hydrateFromDatabase()`, and `CommerceService.hydrateFromDatabase()` reload all persisted records into memory automatically.
