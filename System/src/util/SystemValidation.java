package util;

import com.sun.net.httpserver.HttpExchange;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Map;
import java.util.regex.Pattern;
import service.SessionService;

/**
 * Shared validation, authentication guard, pincode/date parsing, and logging helpers
 * for Flower Mart System modules (functionalities 9-25).
 * Reuses Validation and FlowerValidation without duplicating core logic.
 */
public class SystemValidation {

    private static final Pattern PINCODE_PATTERN = Pattern.compile("^[1-9][0-9]{5}$");
    private static final DateTimeFormatter LOG_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private SystemValidation() {
        // Prevent instantiation
    }

    /** Validate a 6-digit Indian postal pincode. */
    public static boolean isValidPincode(String pincode) {
        return Validation.isNotBlank(pincode) && PINCODE_PATTERN.matcher(pincode.trim()).matches();
    }

    /** Parse YYYY-MM-DD date string strictly; returns null if invalid. */
    public static LocalDate parseDateStrict(String value) {
        if (!Validation.isNotBlank(value)) {
            return null;
        }
        try {
            return LocalDate.parse(value.trim());
        } catch (Exception ex) {
            return null;
        }
    }

    /** Validate star rating strictly between 1 and 5. */
    public static boolean isValidRating(int rating) {
        return rating >= 1 && rating <= 5;
    }

    /** Require an authenticated normal customer session; returns normalized email or sends 401/403 and returns null. */
    public static String requireCustomerEmail(
        HttpExchange exchange,
        SessionService sessionService,
        Map<String, String> bodyParams
    ) throws IOException {
        String token = Validation.extractToken(exchange, bodyParams);
        if (sessionService.getLoggedInAdminEmail(token) != null) {
            Validation.sendJson(
                exchange,
                403,
                Validation.jsonMessage(false, "Please log in with a customer account to use customer shopping features.")
            );
            return null;
        }
        String email = sessionService.getLoggedInUserEmail(token);
        if (email == null) {
            Validation.sendJson(
                exchange,
                401,
                Validation.jsonMessage(false, "Customer authentication required. Please log in first.")
            );
            return null;
        }
        return email;
    }

    /** Require an authenticated admin session; delegates to FlowerValidation.requireAdmin. */
    public static boolean requireAdmin(
        HttpExchange exchange,
        SessionService sessionService,
        Map<String, String> bodyParams
    ) throws IOException {
        return FlowerValidation.requireAdmin(exchange, sessionService, bodyParams);
    }

    /**
     * Resolve caller identity: returns "ADMIN" if admin session, the customer email if user session,
     * or null after sending 401.
     */
    public static String requireCustomerOrAdmin(
        HttpExchange exchange,
        SessionService sessionService,
        Map<String, String> bodyParams
    ) throws IOException {
        String token = Validation.extractToken(exchange, bodyParams);
        if (sessionService.getLoggedInAdminEmail(token) != null) {
            return "ADMIN";
        }
        String email = sessionService.getLoggedInUserEmail(token);
        if (email != null) {
            return email;
        }
        Validation.sendJson(
            exchange,
            401,
            Validation.jsonMessage(false, "Authentication required.")
        );
        return null;
    }

    /** Write an operational log line into System/logs/system.log. */
    public static synchronized void logSystemEvent(String category, String message) {
        try {
            File dir = locateLogsDir();
            if (dir != null) {
                File logFile = new File(dir, "system.log");
                try (PrintWriter out = new PrintWriter(new FileWriter(logFile, StandardCharsets.UTF_8, true))) {
                    out.printf("[%s] [%s] %s%n", LocalDateTime.now().format(LOG_FMT), category, message);
                }
            }
        } catch (Exception ignored) {
            // Logging failures should never interrupt request processing
        }
    }

    public static File locateLogsDir() {
        String[] candidates = new String[] {
            "System/logs",
            "../System/logs",
            "logs"
        };
        for (String path : candidates) {
            File dir = new File(path);
            if (dir.exists() && dir.isDirectory()) {
                return dir;
            }
        }
        File defaultDir = new File("System/logs");
        if (defaultDir.mkdirs()) {
            return defaultDir;
        }
        return null;
    }
}
