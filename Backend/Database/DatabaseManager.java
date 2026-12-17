package database;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/**
 * JDBC Data Access / CRUD Manager for Flower Mart MySQL database (flower_mart_db).
 * Uses PreparedStatements exclusively and manages explicit JDBC transactions
 * for order placement, payment updates, cancellation, and stock changes.
 */
public class DatabaseManager {

    private final DatabaseConnection dbConnection;
    private volatile boolean dbAvailable = false;
    private volatile String lastDbError = "";

    public DatabaseManager(DatabaseConnection dbConnection) {
        this.dbConnection = dbConnection;
    }

    public void setDbAvailable(boolean available, String message) {
        this.dbAvailable = available;
        this.lastDbError = message == null ? "" : message;
    }

    public boolean isDbAvailable() {
        return dbAvailable;
    }

    public String getLastDbError() {
        return lastDbError;
    }

    public DatabaseConnection getDbConnection() {
        return dbConnection;
    }

    /** Verify a plain password against PBKDF2-HMAC-SHA256 or legacy salt:sha256 value. */
    public static boolean verifyPasswordHash(String plainPassword, String storedHash) {
        if (plainPassword == null || storedHash == null) {
            return false;
        }
        try {
            if (storedHash.startsWith("pbkdf2$")) {
                String[] parts = storedHash.split("\\$");
                if (parts.length != 4) return false;
                int iterations = Integer.parseInt(parts[1]);
                byte[] salt = Base64.getDecoder().decode(parts[2]);
                byte[] expected = Base64.getDecoder().decode(parts[3]);
                PBEKeySpec spec = new PBEKeySpec(plainPassword.toCharArray(), salt, iterations, expected.length * 8);
                SecretKeyFactory skf = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256");
                byte[] actual = skf.generateSecret(spec).getEncoded();
                return MessageDigest.isEqual(actual, expected);
            }
            if (!storedHash.contains(":")) {
                return false;
            }
            String[] parts = storedHash.split(":", 2);
            byte[] salt = Base64.getDecoder().decode(parts[0]);
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            md.update(salt);
            byte[] digest = md.digest(plainPassword.getBytes(StandardCharsets.UTF_8));
            String candidate = Base64.getEncoder().encodeToString(digest);
            return MessageDigest.isEqual(
                candidate.getBytes(StandardCharsets.UTF_8),
                parts[1].getBytes(StandardCharsets.UTF_8)
            );
        } catch (Exception ex) {
            return false;
        }
    }

    /** Upgrade a customer's stored password hash in MySQL during PBKDF2 migration. */
    public boolean updateUserPasswordHash(String email, String newPasswordHash) {
        if (!dbAvailable) return false;
        String sql = "UPDATE users SET password_hash = ? WHERE email = ?";
        try (Connection conn = dbConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, newPasswordHash);
            ps.setString(2, email.trim().toLowerCase());
            return ps.executeUpdate() > 0;
        } catch (SQLException ex) {
            this.lastDbError = "User password hash update failed: " + ex.getMessage();
            return false;
        }
    }

    /** Retrieve stored PBKDF2 admin password hash from MySQL admins table. */
    public String getAdminPasswordHash(String email) {
        if (!dbAvailable) return null;
        String sql = "SELECT password_hash FROM admins WHERE email = ?";
        try (Connection conn = dbConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, email.trim().toLowerCase());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getString("password_hash");
                }
            }
        } catch (SQLException ex) {
            this.lastDbError = "Admin hash lookup failed: " + ex.getMessage();
        }
        return null;
    }

    /** Update stored admin password hash in MySQL admins table. */
    public boolean updateAdminPasswordHash(String email, String newPasswordHash) {
        if (!dbAvailable) return false;
        String sql = "UPDATE admins SET password_hash = ? WHERE email = ?";
        try (Connection conn = dbConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, newPasswordHash);
            ps.setString(2, email.trim().toLowerCase());
            return ps.executeUpdate() > 0;
        } catch (SQLException ex) {
            this.lastDbError = "Admin password update failed: " + ex.getMessage();
            return false;
        }
    }

    // -------------------------------------------------------------------------
    // Users CRUD
    // -------------------------------------------------------------------------

    /** Ensure a user exists in MySQL (storing salted password_hash) and return its DB user_id. */
    public Integer upsertUser(String name, String email, String phone, String passwordOrHash) {
        if (!dbAvailable) return null;
        String cleanEmail = email.trim().toLowerCase();
        String storedHash = (passwordOrHash != null && passwordOrHash.contains(":"))
            ? passwordOrHash
            : DatabaseInitializer.hashPassword(passwordOrHash == null ? "" : passwordOrHash);

        try (Connection conn = dbConnection.getConnection()) {
            Integer existingId = findUserIdByEmail(conn, cleanEmail);
            if (existingId != null) {
                String updateSql = "UPDATE users SET name = ?, phone = ? WHERE user_id = ?";
                try (PreparedStatement ps = conn.prepareStatement(updateSql)) {
                    ps.setString(1, name);
                    ps.setString(2, phone);
                    ps.setInt(3, existingId);
                    ps.executeUpdate();
                }
                return existingId;
            }

            String insertSql = "INSERT INTO users (name, email, phone, password_hash, role) VALUES (?, ?, ?, ?, 'USER')";
            try (PreparedStatement ps = conn.prepareStatement(insertSql, Statement.RETURN_GENERATED_KEYS)) {
                ps.setString(1, name);
                ps.setString(2, cleanEmail);
                ps.setString(3, phone);
                ps.setString(4, storedHash);
                ps.executeUpdate();
                try (ResultSet keys = ps.getGeneratedKeys()) {
                    if (keys.next()) {
                        return keys.getInt(1);
                    }
                }
            }
        } catch (SQLException ex) {
            this.lastDbError = "User upsert failed: " + ex.getMessage();
        }
        return null;
    }

    /** Update user profile details including email address in MySQL. */
    public boolean updateUserProfile(String oldEmail, String newName, String newEmail, String newPhone) {
        if (!dbAvailable) return false;
        String sql = "UPDATE users SET name = ?, email = ?, phone = ? WHERE email = ?";
        try (Connection conn = dbConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, newName);
            ps.setString(2, newEmail.trim().toLowerCase());
            ps.setString(3, newPhone);
            ps.setString(4, oldEmail.trim().toLowerCase());
            return ps.executeUpdate() > 0;
        } catch (SQLException ex) {
            this.lastDbError = "User profile update failed: " + ex.getMessage();
            return false;
        }
    }

    public Integer findUserIdByEmail(Connection conn, String email) throws SQLException {
        String sql = "SELECT user_id FROM users WHERE email = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, email.trim().toLowerCase());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getInt("user_id");
                }
            }
        }
        return null;
    }

    /** Count total users in MySQL (or -1 if DB unavailable). */
    public int countUsers() {
        if (!dbAvailable) return -1;
        try (Connection conn = dbConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement("SELECT COUNT(*) FROM users");
             ResultSet rs = ps.executeQuery()) {
            if (rs.next()) return rs.getInt(1);
        } catch (SQLException ex) {
            this.lastDbError = ex.getMessage();
        }
        return -1;
    }

    // -------------------------------------------------------------------------
    // Categories & Flowers & Stock CRUD (with Transactions for Flower + Stock)
    // -------------------------------------------------------------------------

    public boolean saveCategory(String categoryId, String name, String description) {
        if (!dbAvailable) return false;
        String sql = "INSERT INTO categories (category_id, name, description) VALUES (?, ?, ?) "
            + "ON DUPLICATE KEY UPDATE name = VALUES(name), description = VALUES(description)";
        try (Connection conn = dbConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, categoryId);
            ps.setString(2, name);
            ps.setString(3, description == null ? "" : description);
            ps.executeUpdate();
            return true;
        } catch (SQLException ex) {
            this.lastDbError = "Category save failed: " + ex.getMessage();
            return false;
        }
    }

    public boolean deleteCategory(String categoryId) {
        if (!dbAvailable) return false;
        String sql = "DELETE FROM categories WHERE category_id = ?";
        try (Connection conn = dbConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, categoryId);
            return ps.executeUpdate() > 0;
        } catch (SQLException ex) {
            this.lastDbError = "Category delete failed: " + ex.getMessage();
            return false;
        }
    }

    /** Save or update a flower and its stock record inside a JDBC transaction. */
    public boolean saveFlowerAndStock(
        String flowerId,
        String name,
        String description,
        String imagePath,
        String categoryId,
        double price,
        int stockQuantity
    ) {
        if (!dbAvailable) return false;
        String flwSql = "INSERT INTO flowers (flower_id, name, description, image_path, category_id, price) "
            + "VALUES (?, ?, ?, ?, ?, ?) "
            + "ON DUPLICATE KEY UPDATE name = VALUES(name), description = VALUES(description), "
            + "image_path = VALUES(image_path), category_id = VALUES(category_id), price = VALUES(price)";
        String stkSql = "INSERT INTO flower_stock (flower_id, stock_quantity, stock_status) "
            + "VALUES (?, ?, ?) "
            + "ON DUPLICATE KEY UPDATE stock_quantity = VALUES(stock_quantity), stock_status = VALUES(stock_status)";

        try (Connection conn = dbConnection.getConnection()) {
            conn.setAutoCommit(false);
            try (PreparedStatement psFlw = conn.prepareStatement(flwSql);
                 PreparedStatement psStk = conn.prepareStatement(stkSql)) {
                psFlw.setString(1, flowerId);
                psFlw.setString(2, name);
                psFlw.setString(3, description);
                psFlw.setString(4, imagePath);
                if (categoryId == null || categoryId.trim().isEmpty()) {
                    psFlw.setNull(5, Types.VARCHAR);
                } else {
                    psFlw.setString(5, categoryId);
                }
                psFlw.setDouble(6, price);
                psFlw.executeUpdate();

                psStk.setString(1, flowerId);
                psStk.setInt(2, Math.max(0, stockQuantity));
                psStk.setString(3, stockQuantity > 0 ? "In Stock" : "Out of Stock");
                psStk.executeUpdate();

                conn.commit();
                return true;
            } catch (SQLException ex) {
                conn.rollback();
                this.lastDbError = "Flower/stock transaction failed: " + ex.getMessage();
                return false;
            } finally {
                conn.setAutoCommit(true);
            }
        } catch (SQLException ex) {
            this.lastDbError = "Database connection error: " + ex.getMessage();
            return false;
        }
    }

    public boolean deleteFlower(String flowerId) {
        if (!dbAvailable) return false;
        try (Connection conn = dbConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement("DELETE FROM flowers WHERE flower_id = ?")) {
            ps.setString(1, flowerId);
            return ps.executeUpdate() > 0;
        } catch (SQLException ex) {
            this.lastDbError = "Flower delete failed: " + ex.getMessage();
            return false;
        }
    }

    // -------------------------------------------------------------------------
    // Cart & Wishlist CRUD
    // -------------------------------------------------------------------------

    public boolean saveCartItem(String userEmail, String flowerId, int quantity) {
        if (!dbAvailable) return false;
        try (Connection conn = dbConnection.getConnection()) {
            Integer userId = findUserIdByEmail(conn, userEmail);
            if (userId == null) return false;
            String sql = "INSERT INTO cart (user_id, flower_id, bouquet_id, quantity, custom_bouquet_data) VALUES (?, ?, '', ?, NULL) "
                + "ON DUPLICATE KEY UPDATE quantity = VALUES(quantity)";
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, userId);
                ps.setString(2, flowerId);
                ps.setInt(3, quantity);
                ps.executeUpdate();
                return true;
            }
        } catch (SQLException ex) {
            this.lastDbError = "Cart save failed: " + ex.getMessage();
            return false;
        }
    }

    public boolean saveCustomBouquetCartItem(
        String userEmail,
        String primaryFlowerId,
        String bouquetId,
        int quantity,
        String customBouquetData
    ) {
        if (!dbAvailable) return false;
        try (Connection conn = dbConnection.getConnection()) {
            Integer userId = findUserIdByEmail(conn, userEmail);
            if (userId == null) return false;
            String sql = "INSERT INTO cart (user_id, flower_id, bouquet_id, quantity, custom_bouquet_data) VALUES (?, ?, ?, ?, ?) "
                + "ON DUPLICATE KEY UPDATE quantity = VALUES(quantity), custom_bouquet_data = VALUES(custom_bouquet_data)";
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, userId);
                ps.setString(2, primaryFlowerId);
                ps.setString(3, bouquetId);
                ps.setInt(4, quantity);
                ps.setString(5, customBouquetData);
                ps.executeUpdate();
                return true;
            }
        } catch (SQLException ex) {
            this.lastDbError = "Custom bouquet cart save failed: " + ex.getMessage();
            return false;
        }
    }

    public boolean deleteCustomBouquetCartItem(String userEmail, String bouquetId) {
        if (!dbAvailable) return false;
        try (Connection conn = dbConnection.getConnection()) {
            Integer userId = findUserIdByEmail(conn, userEmail);
            if (userId == null) return false;
            try (PreparedStatement ps = conn.prepareStatement("DELETE FROM cart WHERE user_id = ? AND bouquet_id = ?")) {
                ps.setInt(1, userId);
                ps.setString(2, bouquetId);
                ps.executeUpdate();
                return true;
            }
        } catch (SQLException ex) {
            this.lastDbError = "Custom bouquet cart delete failed: " + ex.getMessage();
            return false;
        }
    }

    public boolean deleteCartItem(String userEmail, String flowerId) {
        if (!dbAvailable) return false;
        try (Connection conn = dbConnection.getConnection()) {
            Integer userId = findUserIdByEmail(conn, userEmail);
            if (userId == null) return false;
            String sql = flowerId == null
                ? "DELETE FROM cart WHERE user_id = ?"
                : "DELETE FROM cart WHERE user_id = ? AND flower_id = ? AND bouquet_id = ''";
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, userId);
                if (flowerId != null) ps.setString(2, flowerId);
                ps.executeUpdate();
                return true;
            }
        } catch (SQLException ex) {
            this.lastDbError = "Cart delete failed: " + ex.getMessage();
            return false;
        }
    }

    public boolean addWishlistItem(String userEmail, String flowerId) {
        if (!dbAvailable) return false;
        try (Connection conn = dbConnection.getConnection()) {
            Integer userId = findUserIdByEmail(conn, userEmail);
            if (userId == null) return false;
            String sql = "INSERT IGNORE INTO wishlist (user_id, flower_id) VALUES (?, ?)";
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, userId);
                ps.setString(2, flowerId);
                ps.executeUpdate();
                return true;
            }
        } catch (SQLException ex) {
            this.lastDbError = "Wishlist add failed: " + ex.getMessage();
            return false;
        }
    }

    public boolean removeWishlistItem(String userEmail, String flowerId) {
        if (!dbAvailable) return false;
        try (Connection conn = dbConnection.getConnection()) {
            Integer userId = findUserIdByEmail(conn, userEmail);
            if (userId == null) return false;
            try (PreparedStatement ps = conn.prepareStatement("DELETE FROM wishlist WHERE user_id = ? AND flower_id = ?")) {
                ps.setInt(1, userId);
                ps.setString(2, flowerId);
                ps.executeUpdate();
                return true;
            }
        } catch (SQLException ex) {
            this.lastDbError = "Wishlist remove failed: " + ex.getMessage();
            return false;
        }
    }

    // -------------------------------------------------------------------------
    // Addresses CRUD
    // -------------------------------------------------------------------------

    public boolean saveAddress(
        String addressId,
        String userEmail,
        String fullName,
        String phone,
        String streetAddress,
        String landmark,
        String city,
        String state,
        String pincode,
        String addressType,
        boolean isDefault
    ) {
        if (!dbAvailable) return false;
        try (Connection conn = dbConnection.getConnection()) {
            Integer userId = findUserIdByEmail(conn, userEmail);
            if (userId == null) return false;
            conn.setAutoCommit(false);
            try {
                if (isDefault) {
                    try (PreparedStatement clearDef = conn.prepareStatement("UPDATE addresses SET is_default = 0 WHERE user_id = ?")) {
                        clearDef.setInt(1, userId);
                        clearDef.executeUpdate();
                    }
                }
                String sql = "INSERT INTO addresses (address_id, user_id, full_name, phone, street_address, landmark, city, state, pincode, address_type, is_default) "
                    + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?) "
                    + "ON DUPLICATE KEY UPDATE full_name = VALUES(full_name), phone = VALUES(phone), street_address = VALUES(street_address), "
                    + "landmark = VALUES(landmark), city = VALUES(city), state = VALUES(state), pincode = VALUES(pincode), "
                    + "address_type = VALUES(address_type), is_default = VALUES(is_default)";
                try (PreparedStatement ps = conn.prepareStatement(sql)) {
                    ps.setString(1, addressId);
                    ps.setInt(2, userId);
                    ps.setString(3, fullName);
                    ps.setString(4, phone);
                    ps.setString(5, streetAddress);
                    ps.setString(6, landmark == null ? "" : landmark);
                    ps.setString(7, city);
                    ps.setString(8, state);
                    ps.setString(9, pincode);
                    ps.setString(10, addressType);
                    ps.setBoolean(11, isDefault);
                    ps.executeUpdate();
                }
                conn.commit();
                return true;
            } catch (SQLException ex) {
                conn.rollback();
                this.lastDbError = "Address transaction failed: " + ex.getMessage();
                return false;
            } finally {
                conn.setAutoCommit(true);
            }
        } catch (SQLException ex) {
            this.lastDbError = "Database error: " + ex.getMessage();
            return false;
        }
    }

    public boolean deleteAddress(String addressId) {
        if (!dbAvailable) return false;
        try (Connection conn = dbConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement("DELETE FROM addresses WHERE address_id = ?")) {
            ps.setString(1, addressId);
            return ps.executeUpdate() > 0;
        } catch (SQLException ex) {
            this.lastDbError = "Address delete failed: " + ex.getMessage();
            return false;
        }
    }

    // -------------------------------------------------------------------------
    // Coupons CRUD
    // -------------------------------------------------------------------------

    public boolean saveCoupon(
        String couponId,
        String code,
        String discountType,
        double discountValue,
        double minOrderAmount,
        LocalDate expiryDate,
        boolean active
    ) {
        if (!dbAvailable) return false;
        String sql = "INSERT INTO coupons (coupon_id, code, discount_type, discount_value, min_order_amount, expiry_date, is_active) "
            + "VALUES (?, ?, ?, ?, ?, ?, ?) "
            + "ON DUPLICATE KEY UPDATE code = VALUES(code), discount_type = VALUES(discount_type), "
            + "discount_value = VALUES(discount_value), min_order_amount = VALUES(min_order_amount), "
            + "expiry_date = VALUES(expiry_date), is_active = VALUES(is_active)";
        try (Connection conn = dbConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, couponId);
            ps.setString(2, code);
            ps.setString(3, discountType);
            ps.setDouble(4, discountValue);
            ps.setDouble(5, minOrderAmount);
            ps.setDate(6, Date.valueOf(expiryDate));
            ps.setBoolean(7, active);
            ps.executeUpdate();
            return true;
        } catch (SQLException ex) {
            this.lastDbError = "Coupon save failed: " + ex.getMessage();
            return false;
        }
    }

    public boolean deleteCoupon(String couponId) {
        if (!dbAvailable) return false;
        try (Connection conn = dbConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement("DELETE FROM coupons WHERE coupon_id = ?")) {
            ps.setString(1, couponId);
            return ps.executeUpdate() > 0;
        } catch (SQLException ex) {
            this.lastDbError = "Coupon delete failed: " + ex.getMessage();
            return false;
        }
    }

    // -------------------------------------------------------------------------
    // Order Placement, Tracking, Cancellation & Payment Transactions
    // -------------------------------------------------------------------------

    /**
     * Transactional JDBC persistence for placing an order:
     * inserts order, inserts order_items, reduces flower_stock, creates payment record,
     * and clears the user's cart within a single ACID transaction.
     */
    public boolean savePlacedOrderTransaction(
        String orderId,
        String userEmail,
        String addressId,
        String deliveryAddress,
        String couponCode,
        double subtotal,
        double discountAmount,
        double bouquetAddonCharges,
        double totalAmount,
        String bouquetDetails,
        String invoiceNumber,
        String orderStatus,
        List<Map<String, Object>> items,
        String paymentId,
        String paymentMethod,
        String paymentStatus,
        String transactionRef,
        String paymentNote
    ) {
        if (!dbAvailable) return false;
        try (Connection conn = dbConnection.getConnection()) {
            Integer userId = findUserIdByEmail(conn, userEmail);
            if (userId == null) return false;

            conn.setAutoCommit(false);
            try {
                String orderSql = "INSERT INTO orders (order_id, user_id, address_id, delivery_address, coupon_code, "
                    + "subtotal, discount_amount, bouquet_addon_charges, total_amount, bouquet_details, invoice_number, order_status) "
                    + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
                try (PreparedStatement psOrd = conn.prepareStatement(orderSql)) {
                    psOrd.setString(1, orderId);
                    psOrd.setInt(2, userId);
                    if (addressId == null || addressId.isEmpty()) {
                        psOrd.setNull(3, Types.VARCHAR);
                    } else {
                        psOrd.setString(3, addressId);
                    }
                    psOrd.setString(4, deliveryAddress);
                    if (couponCode == null || couponCode.isEmpty()) {
                        psOrd.setNull(5, Types.VARCHAR);
                    } else {
                        psOrd.setString(5, couponCode);
                    }
                    psOrd.setDouble(6, subtotal);
                    psOrd.setDouble(7, discountAmount);
                    psOrd.setDouble(8, bouquetAddonCharges);
                    psOrd.setDouble(9, totalAmount);
                    if (bouquetDetails == null || bouquetDetails.isEmpty()) {
                        psOrd.setNull(10, Types.VARCHAR);
                    } else {
                        psOrd.setString(10, bouquetDetails);
                    }
                    psOrd.setString(11, invoiceNumber);
                    psOrd.setString(12, orderStatus);
                    psOrd.executeUpdate();
                }

                String itemSql = "INSERT INTO order_items (order_id, flower_id, flower_name, quantity, unit_price, line_total) VALUES (?, ?, ?, ?, ?, ?)";
                String stockSql = "UPDATE flower_stock SET stock_quantity = stock_quantity - ?, "
                    + "stock_status = CASE WHEN (stock_quantity - ?) <= 0 THEN 'Out of Stock' ELSE 'In Stock' END "
                    + "WHERE flower_id = ? AND stock_quantity >= ?";

                try (PreparedStatement psItem = conn.prepareStatement(itemSql);
                     PreparedStatement psStk = conn.prepareStatement(stockSql)) {
                    for (Map<String, Object> item : items) {
                        String flowerId = (String) item.get("flowerId");
                        String flowerName = (String) item.get("flowerName");
                        int qty = (Integer) item.get("quantity");
                        double unitPrice = (Double) item.get("unitPrice");
                        double lineTotal = (Double) item.get("lineTotal");

                        psStk.setInt(1, qty);
                        psStk.setInt(2, qty);
                        psStk.setString(3, flowerId);
                        psStk.setInt(4, qty);
                        int updatedRows = psStk.executeUpdate();
                        if (updatedRows == 0) {
                            throw new SQLException("Insufficient database stock for flower " + flowerId);
                        }

                        psItem.setString(1, orderId);
                        psItem.setString(2, flowerId);
                        psItem.setString(3, flowerName);
                        psItem.setInt(4, qty);
                        psItem.setDouble(5, unitPrice);
                        psItem.setDouble(6, lineTotal);
                        psItem.executeUpdate();
                    }
                }

                String paySql = "INSERT INTO payments (payment_id, order_id, user_id, payment_method, amount, payment_status, transaction_ref, payment_note) "
                    + "VALUES (?, ?, ?, ?, ?, ?, ?, ?)";
                try (PreparedStatement psPay = conn.prepareStatement(paySql)) {
                    psPay.setString(1, paymentId);
                    psPay.setString(2, orderId);
                    psPay.setInt(3, userId);
                    psPay.setString(4, paymentMethod);
                    psPay.setDouble(5, totalAmount);
                    psPay.setString(6, paymentStatus);
                    psPay.setString(7, transactionRef);
                    psPay.setString(8, paymentNote);
                    psPay.executeUpdate();
                }

                try (PreparedStatement psClearCart = conn.prepareStatement("DELETE FROM cart WHERE user_id = ?")) {
                    psClearCart.setInt(1, userId);
                    psClearCart.executeUpdate();
                }

                conn.commit();
                return true;
            } catch (SQLException ex) {
                conn.rollback();
                this.lastDbError = "Order placement transaction failed: " + ex.getMessage();
                return false;
            } finally {
                conn.setAutoCommit(true);
            }
        } catch (SQLException ex) {
            this.lastDbError = "Database error: " + ex.getMessage();
            return false;
        }
    }

    /**
     * Transactional JDBC cancellation: marks order CANCELLED, restores flower_stock,
     * and updates payment status cleanly.
     */
    public boolean cancelOrderTransaction(String orderId, String newPaymentStatus, List<Map<String, Object>> itemsToRestore) {
        if (!dbAvailable) return false;
        try (Connection conn = dbConnection.getConnection()) {
            conn.setAutoCommit(false);
            try {
                try (PreparedStatement psOrd = conn.prepareStatement("UPDATE orders SET order_status = 'CANCELLED' WHERE order_id = ?")) {
                    psOrd.setString(1, orderId);
                    psOrd.executeUpdate();
                }

                String stockSql = "UPDATE flower_stock SET stock_quantity = stock_quantity + ?, stock_status = 'In Stock' WHERE flower_id = ?";
                try (PreparedStatement psStk = conn.prepareStatement(stockSql)) {
                    for (Map<String, Object> item : itemsToRestore) {
                        psStk.setInt(1, (Integer) item.get("quantity"));
                        psStk.setString(2, (String) item.get("flowerId"));
                        psStk.executeUpdate();
                    }
                }

                try (PreparedStatement psPay = conn.prepareStatement("UPDATE payments SET payment_status = ? WHERE order_id = ?")) {
                    psPay.setString(1, newPaymentStatus);
                    psPay.setString(2, orderId);
                    psPay.executeUpdate();
                }

                conn.commit();
                return true;
            } catch (SQLException ex) {
                conn.rollback();
                this.lastDbError = "Order cancellation transaction failed: " + ex.getMessage();
                return false;
            } finally {
                conn.setAutoCommit(true);
            }
        } catch (SQLException ex) {
            this.lastDbError = "Database error: " + ex.getMessage();
            return false;
        }
    }

    public boolean updateOrderStatus(String orderId, String newStatus) {
        if (!dbAvailable) return false;
        try (Connection conn = dbConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement("UPDATE orders SET order_status = ? WHERE order_id = ?")) {
            ps.setString(1, newStatus);
            ps.setString(2, orderId);
            return ps.executeUpdate() > 0;
        } catch (SQLException ex) {
            this.lastDbError = "Order status update failed: " + ex.getMessage();
            return false;
        }
    }

    public boolean updatePaymentStatus(String orderId, String newPaymentStatus, String note) {
        if (!dbAvailable) return false;
        String sql = "UPDATE payments SET payment_status = ?, payment_note = ?, "
            + "paid_at = CASE WHEN ? = 'PAID' THEN CURRENT_TIMESTAMP ELSE paid_at END "
            + "WHERE order_id = ?";
        try (Connection conn = dbConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, newPaymentStatus);
            ps.setString(2, note == null ? "" : note);
            ps.setString(3, newPaymentStatus);
            ps.setString(4, orderId);
            return ps.executeUpdate() > 0;
        } catch (SQLException ex) {
            this.lastDbError = "Payment update failed: " + ex.getMessage();
            return false;
        }
    }

    /**
     * Atomically update verified online payment details and confirm order status in a JDBC transaction.
     */
    public boolean completeVerifiedPaymentTransaction(
        String orderId,
        String newPaymentStatus,
        String transactionRef,
        String paymentNote,
        String newOrderStatus
    ) {
        if (!dbAvailable) return false;
        String paySql = "UPDATE payments SET payment_status = ?, transaction_ref = ?, payment_note = ?, "
            + "paid_at = CASE WHEN ? = 'PAID' THEN CURRENT_TIMESTAMP ELSE paid_at END "
            + "WHERE order_id = ?";
        String ordSql = "UPDATE orders SET order_status = ? WHERE order_id = ?";
        try (Connection conn = dbConnection.getConnection()) {
            conn.setAutoCommit(false);
            try (PreparedStatement psPay = conn.prepareStatement(paySql);
                 PreparedStatement psOrd = conn.prepareStatement(ordSql)) {
                psPay.setString(1, newPaymentStatus);
                psPay.setString(2, transactionRef);
                psPay.setString(3, paymentNote == null ? "" : paymentNote);
                psPay.setString(4, newPaymentStatus);
                psPay.setString(5, orderId);
                psPay.executeUpdate();

                if (newOrderStatus != null && !newOrderStatus.isEmpty()) {
                    psOrd.setString(1, newOrderStatus);
                    psOrd.setString(2, orderId);
                    psOrd.executeUpdate();
                }

                conn.commit();
                return true;
            } catch (SQLException ex) {
                conn.rollback();
                this.lastDbError = "Verified payment transaction failed: " + ex.getMessage();
                return false;
            } finally {
                conn.setAutoCommit(true);
            }
        } catch (SQLException ex) {
            this.lastDbError = "Database error: " + ex.getMessage();
            return false;
        }
    }

    // -------------------------------------------------------------------------
    // Reviews, Contact Messages, Notifications CRUD
    // -------------------------------------------------------------------------

    public boolean saveReview(String reviewId, String flowerId, String userEmail, String customerName, int rating, String comment) {
        if (!dbAvailable) return false;
        try (Connection conn = dbConnection.getConnection()) {
            Integer userId = findUserIdByEmail(conn, userEmail);
            if (userId == null) return false;
            String sql = "INSERT INTO reviews (review_id, flower_id, user_id, customer_name, rating, comment) VALUES (?, ?, ?, ?, ?, ?)";
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, reviewId);
                ps.setString(2, flowerId);
                ps.setInt(3, userId);
                ps.setString(4, customerName);
                ps.setInt(5, rating);
                ps.setString(6, comment);
                ps.executeUpdate();
                return true;
            }
        } catch (SQLException ex) {
            this.lastDbError = "Review save failed: " + ex.getMessage();
            return false;
        }
    }

    public boolean deleteReview(String reviewId) {
        if (!dbAvailable) return false;
        try (Connection conn = dbConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement("DELETE FROM reviews WHERE review_id = ?")) {
            ps.setString(1, reviewId);
            return ps.executeUpdate() > 0;
        } catch (SQLException ex) {
            this.lastDbError = "Review delete failed: " + ex.getMessage();
            return false;
        }
    }

    public boolean saveContactMessage(String messageId, String name, String email, String subject, String message, String status) {
        if (!dbAvailable) return false;
        String sql = "INSERT INTO contact_messages (message_id, name, email, subject, message, status) VALUES (?, ?, ?, ?, ?, ?) "
            + "ON DUPLICATE KEY UPDATE status = VALUES(status)";
        try (Connection conn = dbConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, messageId);
            ps.setString(2, name);
            ps.setString(3, email);
            ps.setString(4, subject);
            ps.setString(5, message);
            ps.setString(6, status);
            ps.executeUpdate();
            return true;
        } catch (SQLException ex) {
            this.lastDbError = "Contact message save failed: " + ex.getMessage();
            return false;
        }
    }

    public boolean saveNotification(
        String notificationId,
        String orderId,
        String recipientEmail,
        String eventType,
        String subject,
        String body,
        String deliveryMode,
        String status
    ) {
        if (!dbAvailable) return false;
        String sql = "INSERT INTO notifications (notification_id, order_id, recipient_email, event_type, subject, body, delivery_mode, status) "
            + "VALUES (?, ?, ?, ?, ?, ?, ?, ?)";
        try (Connection conn = dbConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, notificationId);
            if (orderId == null || orderId.isEmpty()) {
                ps.setNull(2, Types.VARCHAR);
            } else {
                ps.setString(2, orderId);
            }
            ps.setString(3, recipientEmail);
            ps.setString(4, eventType);
            ps.setString(5, subject);
            ps.setString(6, body);
            ps.setString(7, deliveryMode);
            ps.setString(8, status);
            ps.executeUpdate();
            return true;
        } catch (SQLException ex) {
            this.lastDbError = "Notification save failed: " + ex.getMessage();
            return false;
        }
    }

    /** Retrieve list of existing table names in flower_mart_db for diagnostics. */
    public List<String> listDatabaseTables() {
        List<String> tables = new ArrayList<>();
        if (!dbAvailable) return tables;
        try (Connection conn = dbConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement("SHOW TABLES");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                tables.add(rs.getString(1));
            }
        } catch (SQLException ex) {
            this.lastDbError = ex.getMessage();
        }
        return tables;
    }

    /** Read aggregated DB summary counts cleanly using PreparedStatements. */
    public Map<String, Object> getDatabaseHealthSummary() {
        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("driverLoaded", dbConnection.isDriverLoaded());
        summary.put("connected", dbAvailable);
        summary.put("database", "flower_mart_db");
        summary.put("tablesCount", listDatabaseTables().size());
        if (!lastDbError.isEmpty()) {
            summary.put("message", lastDbError);
        } else if (dbAvailable) {
            summary.put("message", "MySQL JDBC connection is healthy.");
        }
        return summary;
    }

    // -------------------------------------------------------------------------
    // Startup Hydration Queries (Persistence across server restarts)
    // -------------------------------------------------------------------------

    public List<Map<String, Object>> loadAllUsers() {
        List<Map<String, Object>> rows = new ArrayList<>();
        if (!dbAvailable) return rows;
        String sql = "SELECT user_id, name, email, phone, password_hash FROM users ORDER BY user_id ASC";
        try (Connection conn = dbConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("userId", rs.getInt("user_id"));
                m.put("name", rs.getString("name"));
                m.put("email", rs.getString("email"));
                m.put("phone", rs.getString("phone"));
                m.put("passwordHash", rs.getString("password_hash"));
                rows.add(m);
            }
        } catch (SQLException ex) {
            this.lastDbError = "Load users failed: " + ex.getMessage();
        }
        return rows;
    }

    public List<Map<String, Object>> loadAllCategories() {
        List<Map<String, Object>> rows = new ArrayList<>();
        if (!dbAvailable) return rows;
        String sql = "SELECT category_id, name, description FROM categories ORDER BY category_id ASC";
        try (Connection conn = dbConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("categoryId", rs.getString("category_id"));
                m.put("name", rs.getString("name"));
                m.put("description", rs.getString("description"));
                rows.add(m);
            }
        } catch (SQLException ex) {
            this.lastDbError = "Load categories failed: " + ex.getMessage();
        }
        return rows;
    }

    public List<Map<String, Object>> loadAllFlowers() {
        List<Map<String, Object>> rows = new ArrayList<>();
        if (!dbAvailable) return rows;
        String sql = "SELECT f.flower_id, f.name, f.description, f.image_path, f.category_id, "
            + "COALESCE(c.name, 'Uncategorized') AS category_name, f.price, COALESCE(s.stock_quantity, 0) AS stock_quantity "
            + "FROM flowers f "
            + "LEFT JOIN categories c ON f.category_id = c.category_id "
            + "LEFT JOIN flower_stock s ON f.flower_id = s.flower_id "
            + "ORDER BY f.flower_id ASC";
        try (Connection conn = dbConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("flowerId", rs.getString("flower_id"));
                m.put("name", rs.getString("name"));
                m.put("description", rs.getString("description"));
                m.put("imagePath", rs.getString("image_path"));
                m.put("categoryId", rs.getString("category_id"));
                m.put("categoryName", rs.getString("category_name"));
                m.put("price", rs.getDouble("price"));
                m.put("stockQuantity", rs.getInt("stock_quantity"));
                rows.add(m);
            }
        } catch (SQLException ex) {
            this.lastDbError = "Load flowers failed: " + ex.getMessage();
        }
        return rows;
    }

    public List<Map<String, Object>> loadAllCoupons() {
        List<Map<String, Object>> rows = new ArrayList<>();
        if (!dbAvailable) return rows;
        String sql = "SELECT coupon_id, code, discount_type, discount_value, min_order_amount, expiry_date, is_active FROM coupons";
        try (Connection conn = dbConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("couponId", rs.getString("coupon_id"));
                m.put("code", rs.getString("code"));
                m.put("discountType", rs.getString("discount_type"));
                m.put("discountValue", rs.getDouble("discount_value"));
                m.put("minOrderAmount", rs.getDouble("min_order_amount"));
                m.put("expiryDate", rs.getDate("expiry_date").toLocalDate());
                m.put("active", rs.getBoolean("is_active"));
                rows.add(m);
            }
        } catch (SQLException ex) {
            this.lastDbError = "Load coupons failed: " + ex.getMessage();
        }
        return rows;
    }

    public List<Map<String, Object>> loadAllAddresses() {
        List<Map<String, Object>> rows = new ArrayList<>();
        if (!dbAvailable) return rows;
        String sql = "SELECT a.address_id, u.email, a.full_name, a.phone, a.street_address, a.landmark, "
            + "a.city, a.state, a.pincode, a.address_type, a.is_default "
            + "FROM addresses a JOIN users u ON a.user_id = u.user_id";
        try (Connection conn = dbConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("addressId", rs.getString("address_id"));
                m.put("userEmail", rs.getString("email"));
                m.put("fullName", rs.getString("full_name"));
                m.put("phone", rs.getString("phone"));
                m.put("streetAddress", rs.getString("street_address"));
                m.put("landmark", rs.getString("landmark"));
                m.put("city", rs.getString("city"));
                m.put("state", rs.getString("state"));
                m.put("pincode", rs.getString("pincode"));
                m.put("addressType", rs.getString("address_type"));
                m.put("isDefault", rs.getBoolean("is_default"));
                rows.add(m);
            }
        } catch (SQLException ex) {
            this.lastDbError = "Load addresses failed: " + ex.getMessage();
        }
        return rows;
    }

    public List<Map<String, Object>> loadAllCartItems() {
        List<Map<String, Object>> rows = new ArrayList<>();
        if (!dbAvailable) return rows;
        String sql = "SELECT u.email, c.flower_id, c.bouquet_id, c.quantity, c.custom_bouquet_data "
            + "FROM cart c JOIN users u ON c.user_id = u.user_id ORDER BY c.cart_id ASC";
        try (Connection conn = dbConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("userEmail", rs.getString("email"));
                m.put("flowerId", rs.getString("flower_id"));
                m.put("bouquetId", rs.getString("bouquet_id"));
                m.put("quantity", rs.getInt("quantity"));
                m.put("customBouquetData", rs.getString("custom_bouquet_data"));
                rows.add(m);
            }
        } catch (SQLException ex) {
            this.lastDbError = "Load cart failed: " + ex.getMessage();
        }
        return rows;
    }

    public List<Map<String, Object>> loadAllWishlistItems() {
        List<Map<String, Object>> rows = new ArrayList<>();
        if (!dbAvailable) return rows;
        String sql = "SELECT u.email, w.flower_id, DATE_FORMAT(w.added_at, '%Y-%m-%d %H:%i:%s') AS added_at "
            + "FROM wishlist w JOIN users u ON w.user_id = u.user_id";
        try (Connection conn = dbConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("userEmail", rs.getString("email"));
                m.put("flowerId", rs.getString("flower_id"));
                m.put("addedAt", rs.getString("added_at"));
                rows.add(m);
            }
        } catch (SQLException ex) {
            this.lastDbError = "Load wishlist failed: " + ex.getMessage();
        }
        return rows;
    }

    public List<Map<String, Object>> loadAllOrders() {
        List<Map<String, Object>> rows = new ArrayList<>();
        if (!dbAvailable) return rows;
        String sql = "SELECT o.order_id, u.email, u.name AS customer_name, o.address_id, o.delivery_address, "
            + "o.coupon_code, o.subtotal, o.discount_amount, o.bouquet_addon_charges, o.total_amount, "
            + "o.bouquet_details, o.invoice_number, o.order_status, "
            + "DATE(o.created_at) AS order_date, DATE_FORMAT(o.created_at, '%Y-%m-%d %H:%i:%s') AS created_at, "
            + "p.payment_id, p.payment_method, p.payment_status, p.transaction_ref, p.payment_note, "
            + "DATE_FORMAT(p.updated_at, '%Y-%m-%d %H:%i:%s') AS payment_updated "
            + "FROM orders o "
            + "JOIN users u ON o.user_id = u.user_id "
            + "LEFT JOIN payments p ON o.order_id = p.order_id "
            + "ORDER BY o.created_at ASC";
        try (Connection conn = dbConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("orderId", rs.getString("order_id"));
                m.put("userEmail", rs.getString("email"));
                m.put("customerName", rs.getString("customer_name"));
                m.put("addressId", rs.getString("address_id"));
                m.put("deliveryAddress", rs.getString("delivery_address"));
                m.put("couponCode", rs.getString("coupon_code"));
                m.put("subtotal", rs.getDouble("subtotal"));
                m.put("discountAmount", rs.getDouble("discount_amount"));
                m.put("bouquetAddonCharges", rs.getDouble("bouquet_addon_charges"));
                m.put("totalAmount", rs.getDouble("total_amount"));
                m.put("bouquetDetails", rs.getString("bouquet_details"));
                m.put("invoiceNumber", rs.getString("invoice_number"));
                m.put("orderStatus", rs.getString("order_status"));
                m.put("orderDate", rs.getDate("order_date").toLocalDate());
                m.put("createdAt", rs.getString("created_at"));
                m.put("paymentId", rs.getString("payment_id"));
                m.put("paymentMethod", rs.getString("payment_method"));
                m.put("paymentStatus", rs.getString("payment_status"));
                m.put("transactionRef", rs.getString("transaction_ref"));
                m.put("paymentNote", rs.getString("payment_note"));
                m.put("paymentUpdated", rs.getString("payment_updated"));
                rows.add(m);
            }
        } catch (SQLException ex) {
            this.lastDbError = "Load orders failed: " + ex.getMessage();
        }
        return rows;
    }

    public List<Map<String, Object>> loadOrderItems(String orderId) {
        List<Map<String, Object>> rows = new ArrayList<>();
        if (!dbAvailable) return rows;
        String sql = "SELECT flower_id, flower_name, quantity, unit_price FROM order_items WHERE order_id = ? ORDER BY order_item_id ASC";
        try (Connection conn = dbConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, orderId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("flowerId", rs.getString("flower_id"));
                    m.put("flowerName", rs.getString("flower_name"));
                    m.put("quantity", rs.getInt("quantity"));
                    m.put("unitPrice", rs.getDouble("unit_price"));
                    rows.add(m);
                }
            }
        } catch (SQLException ex) {
            this.lastDbError = "Load order items failed: " + ex.getMessage();
        }
        return rows;
    }

    public List<Map<String, Object>> loadAllReviews() {
        List<Map<String, Object>> rows = new ArrayList<>();
        if (!dbAvailable) return rows;
        String sql = "SELECT r.review_id, r.flower_id, f.name AS flower_name, u.email, r.customer_name, r.rating, r.comment, "
            + "DATE_FORMAT(r.created_at, '%Y-%m-%d %H:%i:%s') AS created_at "
            + "FROM reviews r "
            + "JOIN flowers f ON r.flower_id = f.flower_id "
            + "JOIN users u ON r.user_id = u.user_id "
            + "ORDER BY r.created_at ASC";
        try (Connection conn = dbConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("reviewId", rs.getString("review_id"));
                m.put("flowerId", rs.getString("flower_id"));
                m.put("flowerName", rs.getString("flower_name"));
                m.put("userEmail", rs.getString("email"));
                m.put("customerName", rs.getString("customer_name"));
                m.put("rating", rs.getInt("rating"));
                m.put("comment", rs.getString("comment"));
                m.put("createdAt", rs.getString("created_at"));
                rows.add(m);
            }
        } catch (SQLException ex) {
            this.lastDbError = "Load reviews failed: " + ex.getMessage();
        }
        return rows;
    }

    public List<Map<String, Object>> loadAllContactMessages() {
        List<Map<String, Object>> rows = new ArrayList<>();
        if (!dbAvailable) return rows;
        String sql = "SELECT message_id, name, email, subject, message, status, "
            + "DATE_FORMAT(created_at, '%Y-%m-%d %H:%i:%s') AS created_at "
            + "FROM contact_messages ORDER BY created_at ASC";
        try (Connection conn = dbConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("messageId", rs.getString("message_id"));
                m.put("name", rs.getString("name"));
                m.put("email", rs.getString("email"));
                m.put("subject", rs.getString("subject"));
                m.put("message", rs.getString("message"));
                m.put("status", rs.getString("status"));
                m.put("createdAt", rs.getString("created_at"));
                rows.add(m);
            }
        } catch (SQLException ex) {
            this.lastDbError = "Load contact messages failed: " + ex.getMessage();
        }
        return rows;
    }

    public List<Map<String, Object>> loadAllNotifications() {
        List<Map<String, Object>> rows = new ArrayList<>();
        if (!dbAvailable) return rows;
        String sql = "SELECT notification_id, order_id, recipient_email, event_type, subject, body, delivery_mode, status, "
            + "DATE_FORMAT(sent_at, '%Y-%m-%d %H:%i:%s') AS sent_at "
            + "FROM notifications ORDER BY sent_at ASC";
        try (Connection conn = dbConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("notificationId", rs.getString("notification_id"));
                m.put("orderId", rs.getString("order_id"));
                m.put("recipientEmail", rs.getString("recipient_email"));
                m.put("eventType", rs.getString("event_type"));
                m.put("subject", rs.getString("subject"));
                m.put("body", rs.getString("body"));
                m.put("deliveryMode", rs.getString("delivery_mode"));
                m.put("status", rs.getString("status"));
                m.put("sentAt", rs.getString("sent_at"));
                rows.add(m);
            }
        } catch (SQLException ex) {
            this.lastDbError = "Load notifications failed: " + ex.getMessage();
        }
        return rows;
    }
}
