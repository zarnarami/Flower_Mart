package admin;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import database.DatabaseManager;
import java.io.IOException;
import java.util.Map;
import service.SessionService;
import util.Validation;

/**
 * HTTP handler for separate Admin Authentication and secure Admin password rotation.
 * Uses PBKDF2-HMAC-SHA256 password verification and prevents normal user sessions
 * from accessing admin endpoints.
 *
 * Endpoints:
 *   POST /api/admin/login
 *   GET  /api/admin/status
 *   POST /api/admin/logout
 *   POST /api/admin/change-password
 */
public class AdminAuthentication implements HttpHandler {

    private final Admin predefinedAdmin;
    private final SessionService sessionService;
    private DatabaseManager dbManager;

    public AdminAuthentication(SessionService sessionService) {
        this.predefinedAdmin = Admin.createDefaultAdmin();
        this.sessionService = sessionService;
    }

    /** Attach DatabaseManager so admin hash loads from and updates MySQL admins table. */
    public void setDatabaseManager(DatabaseManager dbManager) {
        this.dbManager = dbManager;
        if (dbManager != null && dbManager.isDbAvailable()) {
            String dbHash = dbManager.getAdminPasswordHash(predefinedAdmin.getEmail());
            if (Validation.isNotBlank(dbHash)) {
                predefinedAdmin.setPasswordHash(dbHash);
            }
        }
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        if (Validation.handleCorsPreflight(exchange)) {
            return;
        }

        String path = exchange.getRequestURI().getPath();
        String method = exchange.getRequestMethod().toUpperCase();

        if (path.endsWith("/login")) {
            if (!"POST".equals(method)) {
                Validation.sendJson(exchange, 405, Validation.jsonMessage(false, "Method not allowed. Use POST."));
                return;
            }
            handleAdminLogin(exchange);
        } else if (path.endsWith("/logout")) {
            if (!"POST".equals(method)) {
                Validation.sendJson(exchange, 405, Validation.jsonMessage(false, "Method not allowed. Use POST."));
                return;
            }
            handleAdminLogout(exchange);
        } else if (path.endsWith("/status")) {
            if (!"GET".equals(method)) {
                Validation.sendJson(exchange, 405, Validation.jsonMessage(false, "Method not allowed. Use GET."));
                return;
            }
            handleAdminStatus(exchange);
        } else if (path.endsWith("/change-password")) {
            if (!"POST".equals(method)) {
                Validation.sendJson(exchange, 405, Validation.jsonMessage(false, "Method not allowed. Use POST."));
                return;
            }
            handleChangePassword(exchange);
        } else {
            Validation.sendJson(exchange, 404, Validation.jsonMessage(false, "Unknown admin endpoint."));
        }
    }

    private void handleAdminLogin(HttpExchange exchange) throws IOException {
        try {
            String rawBody = Validation.readRequestBody(exchange);
            Map<String, String> params = Validation.parseRequestBody(rawBody);
            String token = Validation.extractToken(exchange, params);

            // Prevent a logged-in normal user token from elevating into admin login
            if (sessionService.isUserSession(token)) {
                Validation.sendJson(exchange, 403, Validation.jsonMessage(false, "Access denied: normal users cannot access admin authentication."));
                return;
            }

            String email = params.get("email");
            String password = params.get("password");

            if (!Validation.isValidEmail(email) || !Validation.isNotBlank(password)) {
                Validation.sendJson(exchange, 400, Validation.jsonMessage(false, "Admin email and password are required."));
                return;
            }

            if (!predefinedAdmin.getEmail().equalsIgnoreCase(email.trim())
                || !Validation.verifyPasswordHash(password, predefinedAdmin.getPasswordHash())) {
                Validation.sendJson(exchange, 401, Validation.jsonMessage(false, "Invalid admin credentials."));
                return;
            }

            // Upgrade legacy hash to PBKDF2-HMAC-SHA256 seamlessly on login
            if (Validation.needsPasswordRehash(predefinedAdmin.getPasswordHash())) {
                String upgraded = Validation.hashPassword(password);
                predefinedAdmin.setPasswordHash(upgraded);
                if (dbManager != null && dbManager.isDbAvailable()) {
                    dbManager.updateAdminPasswordHash(predefinedAdmin.getEmail(), upgraded);
                }
            }

            String adminToken = sessionService.createAdminSession(predefinedAdmin.getEmail());
            String responseJson = "{"
                + "\"success\":true,"
                + "\"message\":\"Admin login successful.\","
                + "\"token\":\"" + Validation.escapeJson(adminToken) + "\","
                + "\"admin\":" + predefinedAdmin.toJson()
                + "}";
            Validation.sendJson(exchange, 200, responseJson);
        } catch (Exception ex) {
            Validation.sendJson(exchange, 500, Validation.jsonMessage(false, "Unexpected server error during admin login."));
        }
    }

    private void handleAdminStatus(HttpExchange exchange) throws IOException {
        String token = Validation.extractToken(exchange, null);

        // Explicitly block normal customer sessions from accessing admin endpoints
        if (sessionService.isUserSession(token)) {
            Validation.sendJson(exchange, 403, Validation.jsonMessage(false, "Access denied: normal users cannot access admin features."));
            return;
        }

        String adminEmail = sessionService.getLoggedInAdminEmail(token);
        if (adminEmail == null) {
            Validation.sendJson(exchange, 401, Validation.jsonMessage(false, "Admin authentication required."));
            return;
        }

        String responseJson = "{"
            + "\"success\":true,"
            + "\"message\":\"Admin session is active.\","
            + "\"admin\":" + predefinedAdmin.toJson()
            + "}";
        Validation.sendJson(exchange, 200, responseJson);
    }

    private void handleAdminLogout(HttpExchange exchange) throws IOException {
        String rawBody = Validation.readRequestBody(exchange);
        Map<String, String> params = Validation.parseRequestBody(rawBody);
        String token = Validation.extractToken(exchange, params);

        if (sessionService.isUserSession(token)) {
            Validation.sendJson(exchange, 403, Validation.jsonMessage(false, "Access denied: normal users cannot manage admin sessions."));
            return;
        }

        if (token == null || !sessionService.invalidateAdminSession(token)) {
            Validation.sendJson(exchange, 401, Validation.jsonMessage(false, "No active admin session found."));
            return;
        }

        Validation.sendJson(exchange, 200, Validation.jsonMessage(true, "Admin logged out successfully."));
    }

    /** Allow authenticated admin to rotate password securely using PBKDF2-HMAC-SHA256. */
    private void handleChangePassword(HttpExchange exchange) throws IOException {
        try {
            String rawBody = Validation.readRequestBody(exchange);
            Map<String, String> params = Validation.parseRequestBody(rawBody);
            String token = Validation.extractToken(exchange, params);

            if (sessionService.isUserSession(token)) {
                Validation.sendJson(exchange, 403, Validation.jsonMessage(false, "Access denied: normal users cannot change admin password."));
                return;
            }
            if (sessionService.getLoggedInAdminEmail(token) == null) {
                Validation.sendJson(exchange, 401, Validation.jsonMessage(false, "Admin authentication required."));
                return;
            }

            String currentPassword = params.get("currentPassword");
            String newPassword = params.get("newPassword");

            if (!Validation.isNotBlank(currentPassword)
                || !Validation.verifyPasswordHash(currentPassword, predefinedAdmin.getPasswordHash())) {
                Validation.sendJson(exchange, 401, Validation.jsonMessage(false, "Current admin password is incorrect."));
                return;
            }
            if (newPassword == null || newPassword.trim().length() < 8) {
                Validation.sendJson(exchange, 400, Validation.jsonMessage(false, "New admin password must be at least 8 characters long."));
                return;
            }

            String newHash = Validation.hashPassword(newPassword.trim());
            predefinedAdmin.setPasswordHash(newHash);
            Admin.saveHashToPrivateConfig(newHash);
            if (dbManager != null && dbManager.isDbAvailable()) {
                dbManager.updateAdminPasswordHash(predefinedAdmin.getEmail(), newHash);
            }

            Validation.sendJson(exchange, 200, Validation.jsonMessage(true, "Admin password updated securely with PBKDF2-HMAC-SHA256."));
        } catch (Exception ex) {
            Validation.sendJson(exchange, 500, Validation.jsonMessage(false, "Unexpected server error while updating admin password."));
        }
    }
}
