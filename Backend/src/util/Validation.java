package util;

import com.sun.net.httpserver.HttpExchange;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import java.util.Properties;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/**
 * Utility class for input validation, JSON parsing, and JSON response formatting.
 * Uses only Core Java standard libraries.
 */
public class Validation {

    private static final Pattern EMAIL_PATTERN =
        Pattern.compile("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");

    private static final Pattern PHONE_PATTERN =
        Pattern.compile("^[6-9]\\d{9}$");

    private static final Pattern JSON_PAIR_PATTERN =
        Pattern.compile("\"([^\"]+)\"\\s*:\\s*(?:\"((?:[^\"\\\\]|\\\\.)*)\"|([^,}\\s]+))");

    private Validation() {
        // Prevent instantiation of utility class
    }

    /** Check that a string is neither null nor empty after trimming. */
    public static boolean isNotBlank(String value) {
        return value != null && !value.trim().isEmpty();
    }

    /** Validate customer full name (at least 2 non-whitespace characters). */
    public static boolean isValidName(String name) {
        return isNotBlank(name) && name.trim().length() >= 2;
    }

    /** Validate email format. */
    public static boolean isValidEmail(String email) {
        return isNotBlank(email) && EMAIL_PATTERN.matcher(email.trim()).matches();
    }

    /** Normalize and validate 10-digit Indian mobile number (allows optional +91 or spaces). */
    public static String normalizePhone(String phone) {
        if (phone == null) return "";
        String cleaned = phone.replaceAll("[\\s\\-+()]", "");
        if (cleaned.startsWith("91") && cleaned.length() == 12) {
            cleaned = cleaned.substring(2);
        }
        return cleaned;
    }

    /** Validate 10-digit Indian mobile number starting with 6-9. */
    public static boolean isValidPhone(String phone) {
        String normalized = normalizePhone(phone);
        return PHONE_PATTERN.matcher(normalized).matches();
    }

    /** Validate password minimum length (at least 6 characters). */
    public static boolean isValidPassword(String password) {
        return password != null && password.trim().length() >= 6;
    }

    private static final int PBKDF2_ITERATIONS = 65536;
    private static final int PBKDF2_KEY_BITS = 256;

    /** Hash a password using PBKDF2-HMAC-SHA256 with a 16-byte random salt. */
    public static String hashPassword(String plainPassword) {
        try {
            byte[] salt = new byte[16];
            new SecureRandom().nextBytes(salt);
            PBEKeySpec spec = new PBEKeySpec(plainPassword.toCharArray(), salt, PBKDF2_ITERATIONS, PBKDF2_KEY_BITS);
            SecretKeyFactory skf = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256");
            byte[] hash = skf.generateSecret(spec).getEncoded();
            return "pbkdf2$" + PBKDF2_ITERATIONS + "$"
                + Base64.getEncoder().encodeToString(salt) + "$"
                + Base64.getEncoder().encodeToString(hash);
        } catch (Exception ex) {
            throw new IllegalStateException("Unable to hash password.", ex);
        }
    }

    /** Return true if stored hash uses an older format and should be upgraded to PBKDF2 on login. */
    public static boolean needsPasswordRehash(String storedHash) {
        return storedHash == null || !storedHash.startsWith("pbkdf2$");
    }

    /** Verify a plain-text password against PBKDF2-HMAC-SHA256 or legacy salted SHA-256 hashes. */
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

            // Legacy salted SHA-256 fallback (salt:hash) for seamless account migration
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

    /** Escape special characters for safe JSON string output. */
    public static String escapeJson(String value) {
        if (value == null) return "";
        return value
            .replace("\\", "\\\\")
            .replace("\"", "\\\"")
            .replace("\n", "\\n")
            .replace("\r", "\\r")
            .replace("\t", "\\t");
    }

    /** Build a simple JSON status message response. */
    public static String jsonMessage(boolean success, String message) {
        return "{\"success\":" + success + ",\"message\":\"" + escapeJson(message) + "\"}";
    }

    /**
     * Parse a flat JSON object body (e.g. {"email":"a@b.com","password":"..."})
     * or URL-encoded form body into a key-value map.
     */
    public static Map<String, String> parseRequestBody(String body) {
        Map<String, String> result = new HashMap<>();
        if (body == null || body.trim().isEmpty()) {
            return result;
        }

        String trimmed = body.trim();
        if (trimmed.startsWith("{")) {
            Matcher matcher = JSON_PAIR_PATTERN.matcher(trimmed);
            while (matcher.find()) {
                String key = matcher.group(1);
                String strVal = matcher.group(2);
                String rawVal = matcher.group(3);
                String val = strVal != null
                    ? strVal.replace("\\\"", "\"").replace("\\\\", "\\")
                    : (rawVal != null && !"null".equals(rawVal) ? rawVal : "");
                result.put(key, val);
            }
        } else {
            // Fallback: application/x-www-form-urlencoded
            String[] pairs = trimmed.split("&");
            for (String pair : pairs) {
                int idx = pair.indexOf('=');
                if (idx > 0) {
                    String k = URLDecoder.decode(pair.substring(0, idx), StandardCharsets.UTF_8);
                    String v = URLDecoder.decode(pair.substring(idx + 1), StandardCharsets.UTF_8);
                    result.put(k, v);
                }
            }
        }
        return result;
    }

    private static volatile String cachedAllowedCorsOrigin = null;

    /** Resolve CORS origin from FLOWERMART_ALLOWED_ORIGIN or System/config/server.properties. */
    public static String getAllowedCorsOrigin() {
        String envOrigin = System.getenv("FLOWERMART_ALLOWED_ORIGIN");
        if (envOrigin != null && !envOrigin.trim().isEmpty()) {
            return envOrigin.trim();
        }
        if (cachedAllowedCorsOrigin != null) {
            return cachedAllowedCorsOrigin;
        }
        String resolved = "*";
        for (String path : new String[] { "System/config/server.properties", "../System/config/server.properties", "config/server.properties" }) {
            File file = new File(path);
            if (file.exists() && file.isFile()) {
                Properties props = new Properties();
                try (FileInputStream fis = new FileInputStream(file)) {
                    props.load(fis);
                    String propOrigin = props.getProperty("cors.allowedOrigin");
                    if (propOrigin != null && !propOrigin.trim().isEmpty()) {
                        resolved = propOrigin.trim();
                    }
                } catch (Exception ignored) {}
                break;
            }
        }
        cachedAllowedCorsOrigin = resolved;
        return resolved;
    }

    /** Add environment-aware CORS headers and handle OPTIONS preflight requests. */
    public static boolean handleCorsPreflight(HttpExchange exchange) throws IOException {
        String allowedOrigin = getAllowedCorsOrigin();
        String requestOrigin = exchange.getRequestHeaders().getFirst("Origin");
        if (!"*".equals(allowedOrigin) && allowedOrigin.contains(",")) {
            String matched = "";
            for (String candidate : allowedOrigin.split(",")) {
                if (requestOrigin != null && requestOrigin.trim().equalsIgnoreCase(candidate.trim())) {
                    matched = candidate.trim();
                    break;
                }
            }
            exchange.getResponseHeaders().set("Access-Control-Allow-Origin", matched.isEmpty() ? allowedOrigin.split(",")[0].trim() : matched);
            exchange.getResponseHeaders().set("Vary", "Origin");
        } else {
            exchange.getResponseHeaders().set("Access-Control-Allow-Origin", allowedOrigin);
            if (!"*".equals(allowedOrigin)) {
                exchange.getResponseHeaders().set("Vary", "Origin");
            }
        }
        exchange.getResponseHeaders().set("Access-Control-Allow-Methods", "GET, POST, PUT, DELETE, OPTIONS");
        exchange.getResponseHeaders().set("Access-Control-Allow-Headers", "Content-Type, Authorization, X-Auth-Token");
        if ("OPTIONS".equalsIgnoreCase(exchange.getRequestMethod())) {
            exchange.sendResponseHeaders(204, -1);
            exchange.close();
            return true;
        }
        return false;
    }

    /** Read full UTF-8 request body from HttpExchange. */
    public static String readRequestBody(HttpExchange exchange) throws IOException {
        try (InputStream is = exchange.getRequestBody()) {
            return new String(is.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    /** Extract Bearer token or X-Auth-Token header from the request. */
    public static String extractToken(HttpExchange exchange, Map<String, String> bodyParams) {
        String auth = exchange.getRequestHeaders().getFirst("Authorization");
        if (auth != null && auth.startsWith("Bearer ")) {
            return auth.substring(7).trim();
        }
        String custom = exchange.getRequestHeaders().getFirst("X-Auth-Token");
        if (custom != null && !custom.trim().isEmpty()) {
            return custom.trim();
        }
        if (bodyParams != null && bodyParams.containsKey("token")) {
            return bodyParams.get("token");
        }
        return null;
    }

    /** Send a JSON response with the given HTTP status code. */
    public static void sendJson(HttpExchange exchange, int statusCode, String jsonBody) throws IOException {
        byte[] bytes = jsonBody.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=UTF-8");
        exchange.sendResponseHeaders(statusCode, bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }
}
