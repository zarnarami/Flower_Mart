package admin;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.util.Properties;
import util.Validation;

/**
 * Model class representing the Flower Mart administrator.
 * Stores PBKDF2-HMAC-SHA256 password hashes loaded from MySQL, private config,
 * or environment overrides (never exposes plain-text passwords in API responses).
 */
public class Admin {

    private final String adminId;
    private final String username;
    private final String email;
    private volatile String passwordHash;
    private final String role;

    public Admin(String adminId, String username, String email, String passwordHash) {
        this.adminId = adminId;
        this.username = username;
        this.email = email;
        this.passwordHash = passwordHash;
        this.role = "ADMIN";
    }

    /** Create the Flower Mart admin account using private config, env override, or default initial secret. */
    public static Admin createDefaultAdmin() {
        String configuredHash = loadHashFromPrivateConfig();
        if (Validation.isNotBlank(configuredHash)) {
            return new Admin("ADM-001", "Zarna Rami (Admin)", "admin@flowermart.in", configuredHash.trim());
        }

        String envAdminPass = System.getenv("FLOWERMART_ADMIN_PASSWORD");
        String initialSecret = (envAdminPass != null && !envAdminPass.trim().isEmpty())
            ? envAdminPass.trim()
            : "Admin@123";
        return new Admin(
            "ADM-001",
            "Zarna Rami (Admin)",
            "admin@flowermart.in",
            Validation.hashPassword(initialSecret)
        );
    }

    private static String loadHashFromPrivateConfig() {
        for (String path : new String[] { "System/config/admin.properties", "../System/config/admin.properties", "config/admin.properties" }) {
            File file = new File(path);
            if (file.exists() && file.isFile()) {
                Properties props = new Properties();
                try (FileInputStream fis = new FileInputStream(file)) {
                    props.load(fis);
                    return props.getProperty("admin.passwordHash");
                } catch (Exception ignored) {
                    return null;
                }
            }
        }
        return null;
    }

    /** Persist rotated PBKDF2 admin password hash to private System/config/admin.properties. */
    public static boolean saveHashToPrivateConfig(String newPasswordHash) {
        File target = null;
        for (String path : new String[] { "System/config", "../System/config", "config" }) {
            File dir = new File(path);
            if (dir.exists() && dir.isDirectory()) {
                target = new File(dir, "admin.properties");
                break;
            }
        }
        if (target == null) {
            return false;
        }
        Properties props = new Properties();
        props.setProperty("admin.email", "admin@flowermart.in");
        props.setProperty("admin.passwordHash", newPasswordHash);
        try (FileOutputStream fos = new FileOutputStream(target)) {
            props.store(fos, "Flower Mart Private Admin Credentials (PBKDF2-HMAC-SHA256)");
            return true;
        } catch (Exception ex) {
            return false;
        }
    }

    public String getAdminId() {
        return adminId;
    }

    public String getUsername() {
        return username;
    }

    public String getEmail() {
        return email;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public void setPasswordHash(String passwordHash) {
        this.passwordHash = passwordHash;
    }

    public String getRole() {
        return role;
    }

    /** Convert admin details to JSON without exposing password. */
    public String toJson() {
        return "{"
            + "\"adminId\":\"" + Validation.escapeJson(adminId) + "\","
            + "\"username\":\"" + Validation.escapeJson(username) + "\","
            + "\"email\":\"" + Validation.escapeJson(email) + "\","
            + "\"role\":\"" + Validation.escapeJson(role) + "\""
            + "}";
    }
}
