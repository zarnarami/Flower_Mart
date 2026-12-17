package user;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import java.io.IOException;
import java.util.Map;
import service.SessionService;
import service.UserService;
import util.Validation;

/**
 * HTTP handler for viewing and updating the logged-in customer's profile.
 * Endpoints:
 *   GET /api/users/profile
 *   PUT /api/users/profile (or POST)
 */
public class UserProfile implements HttpHandler {

    private final UserService userService;
    private final SessionService sessionService;

    public UserProfile(UserService userService, SessionService sessionService) {
        this.userService = userService;
        this.sessionService = sessionService;
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        if (Validation.handleCorsPreflight(exchange)) {
            return;
        }

        String method = exchange.getRequestMethod().toUpperCase();
        if ("GET".equals(method)) {
            handleViewProfile(exchange);
        } else if ("PUT".equals(method) || "POST".equals(method)) {
            handleUpdateProfile(exchange);
        } else {
            Validation.sendJson(exchange, 405, Validation.jsonMessage(false, "Method not allowed. Use GET or PUT."));
        }
    }

    private void handleViewProfile(HttpExchange exchange) throws IOException {
        String token = Validation.extractToken(exchange, null);
        String email = sessionService.getLoggedInUserEmail(token);
        if (email == null) {
            Validation.sendJson(exchange, 401, Validation.jsonMessage(false, "Authentication required. Please log in first."));
            return;
        }

        User user = userService.getUserByEmail(email);
        if (user == null) {
            Validation.sendJson(exchange, 404, Validation.jsonMessage(false, "User profile not found."));
            return;
        }

        String responseJson = "{\"success\":true,\"user\":" + user.toJson() + "}";
        Validation.sendJson(exchange, 200, responseJson);
    }

    private void handleUpdateProfile(HttpExchange exchange) throws IOException {
        try {
            String rawBody = Validation.readRequestBody(exchange);
            Map<String, String> params = Validation.parseRequestBody(rawBody);
            String token = Validation.extractToken(exchange, params);

            String currentEmail = sessionService.getLoggedInUserEmail(token);
            if (currentEmail == null) {
                Validation.sendJson(exchange, 401, Validation.jsonMessage(false, "Authentication required. Please log in first."));
                return;
            }

            String newName = params.get("name");
            String newEmail = params.get("email");
            String newPhone = params.get("phone");

            User updated = userService.updateUserProfile(currentEmail, newName, newEmail, newPhone);
            String responseJson = "{"
                + "\"success\":true,"
                + "\"message\":\"Profile updated successfully.\","
                + "\"user\":" + updated.toJson()
                + "}";
            Validation.sendJson(exchange, 200, responseJson);
        } catch (IllegalArgumentException ex) {
            Validation.sendJson(exchange, 400, Validation.jsonMessage(false, ex.getMessage()));
        } catch (IllegalStateException ex) {
            Validation.sendJson(exchange, 401, Validation.jsonMessage(false, ex.getMessage()));
        } catch (Exception ex) {
            Validation.sendJson(exchange, 500, Validation.jsonMessage(false, "Unexpected error while updating profile."));
        }
    }
}
