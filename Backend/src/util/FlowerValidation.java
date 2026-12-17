package util;

import com.sun.net.httpserver.HttpExchange;
import java.io.IOException;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import service.SessionService;

/**
 * Validation and HTTP helper utilities for Flower, Category, Price, and Stock modules.
 * Reuses core JSON/HTTP helpers from Validation without modifying existing functionality.
 */
public class FlowerValidation {

    private FlowerValidation() {
        // Prevent instantiation of utility class
    }

    /** Check if a flower name is non-empty and at least 2 characters long. */
    public static boolean isValidFlowerName(String name) {
        return Validation.isNotBlank(name) && name.trim().length() >= 2;
    }

    /** Check if a category name is non-empty and at least 2 characters long. */
    public static boolean isValidCategoryName(String name) {
        return Validation.isNotBlank(name) && name.trim().length() >= 2;
    }

    /** Check if a flower description is non-empty. */
    public static boolean isValidDescription(String description) {
        return Validation.isNotBlank(description) && description.trim().length() >= 3;
    }

    /** Check if an image path is provided and does not contain unsafe traversal segments. */
    public static boolean isValidImagePath(String imagePath) {
        if (!Validation.isNotBlank(imagePath)) {
            return false;
        }
        String trimmed = imagePath.trim();
        return !trimmed.contains("..");
    }

    /** Validate that a flower price is strictly greater than zero. */
    public static boolean isValidPrice(double price) {
        return !Double.isNaN(price) && !Double.isInfinite(price) && price > 0;
    }

    /** Validate that stock quantity is zero or positive. */
    public static boolean isValidStockQuantity(int quantity) {
        return quantity >= 0;
    }

    /** Parse a double strictly; returns null if missing or invalid. */
    public static Double parseDoubleStrict(String value) {
        if (!Validation.isNotBlank(value)) {
            return null;
        }
        try {
            return Double.parseDouble(value.trim());
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    /** Parse an integer strictly; returns null if missing or invalid. */
    public static Integer parseIntStrict(String value) {
        if (!Validation.isNotBlank(value)) {
            return null;
        }
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    /** Format a price in Indian Rupees using Unicode escape so Windows CMD compilation preserves the symbol. */
    public static String formatRupees(double amount) {
        if (Math.abs(amount - Math.rint(amount)) < 0.0001) {
            return "\u20B9" + Math.round(amount);
        }
        return String.format("\u20B9%.2f", amount);
    }

    /** Parse URL query parameters (e.g. ?flowerId=FLW-001&quantity=4) into a map. */
    public static Map<String, String> parseQueryParams(String rawQuery) {
        Map<String, String> params = new HashMap<>();
        if (rawQuery == null || rawQuery.trim().isEmpty()) {
            return params;
        }
        String[] pairs = rawQuery.split("&");
        for (String pair : pairs) {
            int idx = pair.indexOf('=');
            if (idx > 0) {
                String key = URLDecoder.decode(pair.substring(0, idx), StandardCharsets.UTF_8);
                String val = URLDecoder.decode(pair.substring(idx + 1), StandardCharsets.UTF_8);
                params.put(key, val);
            } else if (!pair.isEmpty()) {
                params.put(URLDecoder.decode(pair, StandardCharsets.UTF_8), "");
            }
        }
        return params;
    }

    /** Resolve an ID parameter from either query string or request body. */
    public static String resolveParam(Map<String, String> queryParams, Map<String, String> bodyParams, String... keys) {
        for (String key : keys) {
            if (queryParams != null && Validation.isNotBlank(queryParams.get(key))) {
                return queryParams.get(key).trim();
            }
            if (bodyParams != null && Validation.isNotBlank(bodyParams.get(key))) {
                return bodyParams.get(key).trim();
            }
        }
        return null;
    }

    /** Handle CORS preflight via shared Validation environment-aware CORS configuration. */
    public static boolean handleCorsPreflight(HttpExchange exchange) throws IOException {
        return Validation.handleCorsPreflight(exchange);
    }

    /**
     * Enforce admin-only access on write operations.
     * Blocks normal customer sessions with 403 and unauthenticated requests with 401.
     */
    public static boolean requireAdmin(
        HttpExchange exchange,
        SessionService sessionService,
        Map<String, String> bodyParams
    ) throws IOException {
        String token = Validation.extractToken(exchange, bodyParams);

        if (sessionService.isUserSession(token)) {
            Validation.sendJson(
                exchange,
                403,
                Validation.jsonMessage(false, "Access denied: only authenticated admins can manage flowers, categories, prices, or stock.")
            );
            return false;
        }

        if (sessionService.getLoggedInAdminEmail(token) == null) {
            Validation.sendJson(
                exchange,
                401,
                Validation.jsonMessage(false, "Admin authentication required for management operations.")
            );
            return false;
        }

        return true;
    }
}
