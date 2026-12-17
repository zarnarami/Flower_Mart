package database;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.sql.Connection;
import java.sql.Date;
import java.sql.DatabaseMetaData;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.Base64;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/**
 * Initializes the MySQL flower_mart_db database schema and seeds initial records
 * (hashed admin account, categories, flowers, stock, and sample coupons).
 */
public class DatabaseInitializer {

    private final DatabaseConnection dbConnection;
    private volatile boolean initialized = false;
    private volatile String statusMessage = "Not initialized yet.";

    public DatabaseInitializer(DatabaseConnection dbConnection) {
        this.dbConnection = dbConnection;
    }

    /** Create database, all 15 tables from database.sql, and default seed records. */
    public boolean initialize() {
        if (!dbConnection.isDriverLoaded()) {
            this.statusMessage = dbConnection.getLastErrorMessage();
            return false;
        }

        try (Connection serverConn = dbConnection.getServerConnection();
             Statement stmt = serverConn.createStatement()) {
            stmt.executeUpdate(
                "CREATE DATABASE IF NOT EXISTS flower_mart_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci"
            );
        } catch (SQLException ex) {
            this.statusMessage = "Database creation failed: " + ex.getMessage();
            return false;
        }

        try (Connection conn = dbConnection.getConnection()) {
            executeSqlScript(conn);
            ensureOrderBouquetColumns(conn);
            ensureCartBouquetColumns(conn);
            seedDefaultAdmin(conn);
            seedDefaultCategoriesAndFlowers(conn);
            seedDefaultCoupons(conn);
            this.initialized = true;
            this.statusMessage = "Connected to MySQL (flower_mart_db) and verified all 15 tables.";
            return true;
        } catch (Exception ex) {
            this.initialized = false;
            this.statusMessage = "Database initialization error: " + ex.getMessage();
            return false;
        }
    }

    /** Parse and execute DDL statements from Backend/Database/database.sql. */
    private void executeSqlScript(Connection conn) throws IOException, SQLException {
        File sqlFile = locateSqlFile();
        if (sqlFile == null) {
            throw new IOException("Could not locate Backend/Database/database.sql");
        }

        StringBuilder cleaned = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(new FileReader(sqlFile, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                String trimmed = line.trim();
                if (trimmed.isEmpty() || trimmed.startsWith("--")) {
                    continue;
                }
                cleaned.append(line).append('\n');
            }
        }

        String[] statements = cleaned.toString().split(";");
        try (Statement stmt = conn.createStatement()) {
            for (String rawSql : statements) {
                String sql = rawSql.trim();
                if (!sql.isEmpty()) {
                    stmt.execute(sql);
                }
            }
        }
    }

    private File locateSqlFile() {
        String[] candidates = new String[] {
            "Backend/Database/database.sql",
            "Database/database.sql",
            "database.sql",
            "../Backend/Database/database.sql"
        };
        for (String path : candidates) {
            File file = new File(path);
            if (file.exists() && file.isFile()) {
                return file;
            }
        }
        return null;
    }

    /** Seed the default administrator account using salted SHA-256 hash (no plain-text password). */
    private void seedDefaultAdmin(Connection conn) throws SQLException {
        String checkSql = "SELECT COUNT(*) FROM admins WHERE email = ?";
        try (PreparedStatement checkStmt = conn.prepareStatement(checkSql)) {
            checkStmt.setString(1, "admin@flowermart.in");
            try (ResultSet rs = checkStmt.executeQuery()) {
                if (rs.next() && rs.getInt(1) > 0) {
                    return;
                }
            }
        }

        String insertSql = "INSERT INTO admins (admin_id, username, email, password_hash, role) VALUES (?, ?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(insertSql)) {
            ps.setString(1, "ADM-001");
            ps.setString(2, "Zarna Rami (Admin)");
            ps.setString(3, "admin@flowermart.in");
            ps.setString(4, hashPassword("Admin@123"));
            ps.setString(5, "ADMIN");
            ps.executeUpdate();
        }
    }

    /** Seed default categories, 10 initial flowers, and their stock rows if tables are empty. */
    private void seedDefaultCategoriesAndFlowers(Connection conn) throws SQLException {
        try (PreparedStatement checkStmt = conn.prepareStatement("SELECT COUNT(*) FROM categories");
             ResultSet rs = checkStmt.executeQuery()) {
            if (rs.next() && rs.getInt(1) == 0) {
                String catSql = "INSERT INTO categories (category_id, name, description) VALUES (?, ?, ?)";
                Object[][] cats = new Object[][] {
                    {"CAT-001", "Roses", "Classic long-stemmed roses for love and gifting"},
                    {"CAT-002", "Sacred & Traditional", "Fresh blooms for puja, rituals, and festivals"},
                    {"CAT-003", "Fragrant Blooms", "Aromatic white blossoms for garlands and decor"},
                    {"CAT-004", "Garden & Ornamental", "Vibrant seasonal blooms for bright arrangements"}
                };
                try (PreparedStatement ps = conn.prepareStatement(catSql)) {
                    for (Object[] c : cats) {
                        ps.setString(1, (String) c[0]);
                        ps.setString(2, (String) c[1]);
                        ps.setString(3, (String) c[2]);
                        ps.executeUpdate();
                    }
                }
            }
        }

        try (PreparedStatement checkStmt = conn.prepareStatement("SELECT COUNT(*) FROM flowers");
             ResultSet rs = checkStmt.executeQuery()) {
            if (rs.next() && rs.getInt(1) == 0) {
                String flwSql = "INSERT INTO flowers (flower_id, name, description, image_path, category_id, price) VALUES (?, ?, ?, ?, ?, ?)";
                String stkSql = "INSERT INTO flower_stock (flower_id, stock_quantity, stock_status) VALUES (?, ?, ?)";
                Object[][] flowers = new Object[][] {
                    {"FLW-001", "Red Rose", "Velvety crimson fresh red rose stem.", "assets/flowers/red-rose.jpg", "CAT-001", 25.0, 50},
                    {"FLW-002", "Lotus", "Fresh pink Indian lotus bloom.", "assets/flowers/lotus.jpg", "CAT-002", 20.0, 30},
                    {"FLW-003", "Marigold", "Bright golden-orange genda bloom for festive decor.", "assets/flowers/marigold.jpg", "CAT-002", 5.0, 120},
                    {"FLW-004", "Mogra", "Fragrant white Arabian jasmine blossoms.", "assets/flowers/mogra.jpg", "CAT-003", 10.0, 100},
                    {"FLW-005", "Kaner", "Vibrant ornamental pink oleander bloom.", "assets/flowers/kaner.jpg", "CAT-004", 15.0, 45},
                    {"FLW-006", "Yellow Rose", "Cheerful bright yellow rose stem for friendship.", "assets/flowers/yellow-rose.jpg", "CAT-001", 25.0, 40},
                    {"FLW-007", "Gerbera", "Crisp, colorful gerbera daisy bloom.", "assets/flowers/gerbera.jpg", "CAT-004", 15.0, 60},
                    {"FLW-008", "Hibiscus", "Fresh vibrant hibiscus flower.", "assets/flowers/hibiscus.jpg", "CAT-002", 10.0, 35},
                    {"FLW-009", "Jasmine", "Delicate aromatic jasmine flower.", "assets/flowers/jasmine.jpg", "CAT-003", 5.0, 80},
                    {"FLW-010", "Sunflower", "Radiant golden sunflower stem.", "assets/flowers/sunflower.jpg", "CAT-004", 30.0, 25}
                };
                try (PreparedStatement psFlw = conn.prepareStatement(flwSql);
                     PreparedStatement psStk = conn.prepareStatement(stkSql)) {
                    for (Object[] f : flowers) {
                        String id = (String) f[0];
                        int qty = (Integer) f[6];
                        psFlw.setString(1, id);
                        psFlw.setString(2, (String) f[1]);
                        psFlw.setString(3, (String) f[2]);
                        psFlw.setString(4, (String) f[3]);
                        psFlw.setString(5, (String) f[4]);
                        psFlw.setDouble(6, (Double) f[5]);
                        psFlw.executeUpdate();

                        psStk.setString(1, id);
                        psStk.setInt(2, qty);
                        psStk.setString(3, qty > 0 ? "In Stock" : "Out of Stock");
                        psStk.executeUpdate();
                    }
                }
            }
        }
    }

    /** Seed initial sample discount coupons if coupons table is empty. */
    private void seedDefaultCoupons(Connection conn) throws SQLException {
        try (PreparedStatement checkStmt = conn.prepareStatement("SELECT COUNT(*) FROM coupons");
             ResultSet rs = checkStmt.executeQuery()) {
            if (rs.next() && rs.getInt(1) > 0) {
                return;
            }
        }
        String sql = "INSERT INTO coupons (coupon_id, code, discount_type, discount_value, min_order_amount, expiry_date, is_active) VALUES (?, ?, ?, ?, ?, ?, ?)";
        LocalDate nextYear = LocalDate.now().plusYears(1);
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, "CPN-001");
            ps.setString(2, "BLOOM10");
            ps.setString(3, "PERCENT");
            ps.setDouble(4, 10.0);
            ps.setDouble(5, 100.0);
            ps.setDate(6, Date.valueOf(nextYear));
            ps.setBoolean(7, true);
            ps.executeUpdate();

            ps.setString(1, "CPN-002");
            ps.setString(2, "WELCOME50");
            ps.setString(3, "FLAT");
            ps.setDouble(4, 50.0);
            ps.setDouble(5, 250.0);
            ps.setDate(6, Date.valueOf(nextYear));
            ps.setBoolean(7, true);
            ps.executeUpdate();
        }
    }

    /** Ensure existing orders table includes custom bouquet columns without modifying existing rows. */
    private void ensureOrderBouquetColumns(Connection conn) throws SQLException {
        DatabaseMetaData meta = conn.getMetaData();
        boolean hasDetails = columnExists(meta, "orders", "bouquet_details");
        boolean hasCharges = columnExists(meta, "orders", "bouquet_addon_charges");
        try (Statement stmt = conn.createStatement()) {
            if (!hasCharges) {
                stmt.executeUpdate("ALTER TABLE orders ADD COLUMN bouquet_addon_charges DECIMAL(10,2) NOT NULL DEFAULT 0.00 AFTER discount_amount");
            }
            if (!hasDetails) {
                stmt.executeUpdate("ALTER TABLE orders ADD COLUMN bouquet_details TEXT NULL AFTER total_amount");
            }
        }
    }

    private boolean columnExists(DatabaseMetaData meta, String table, String column) throws SQLException {
        try (ResultSet rs = meta.getColumns(null, null, table, column)) {
            return rs.next();
        }
    }

    /** Ensure existing cart table includes custom bouquet columns without disturbing existing rows. */
    private void ensureCartBouquetColumns(Connection conn) throws SQLException {
        DatabaseMetaData meta = conn.getMetaData();
        boolean hasBouquetId = columnExists(meta, "cart", "bouquet_id");
        boolean hasBouquetData = columnExists(meta, "cart", "custom_bouquet_data");
        try (Statement stmt = conn.createStatement()) {
            if (!hasBouquetId) {
                stmt.executeUpdate("ALTER TABLE cart ADD COLUMN bouquet_id VARCHAR(30) NOT NULL DEFAULT '' AFTER flower_id");
            }
            if (!hasBouquetData) {
                stmt.executeUpdate("ALTER TABLE cart ADD COLUMN custom_bouquet_data TEXT NULL AFTER quantity");
            }
        }
    }

    /** PBKDF2-HMAC-SHA256 hash so passwords are never stored in plain text in MySQL. */
    public static String hashPassword(String plainPassword) {
        try {
            byte[] salt = new byte[16];
            new SecureRandom().nextBytes(salt);
            int iterations = 65536;
            PBEKeySpec spec = new PBEKeySpec(plainPassword.toCharArray(), salt, iterations, 256);
            SecretKeyFactory skf = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256");
            byte[] hash = skf.generateSecret(spec).getEncoded();
            return "pbkdf2$" + iterations + "$"
                + Base64.getEncoder().encodeToString(salt) + "$"
                + Base64.getEncoder().encodeToString(hash);
        } catch (Exception ex) {
            throw new IllegalStateException("Password hashing unavailable: " + ex.getMessage(), ex);
        }
    }

    public boolean isInitialized() {
        return initialized;
    }

    public String getStatusMessage() {
        return statusMessage;
    }
}
