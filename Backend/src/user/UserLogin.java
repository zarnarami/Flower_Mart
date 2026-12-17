package user;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import java.io.IOException;
import java.util.Map;
import service.SessionService;
import service.UserService;
import util.Validation;

/**
 * HTTP handler for Customer Login and Logout.
 * Endpoints:
 *   POST /api/users/login
 *   POST /api/users/logout
 */
public class UserLogin implements HttpHandler {

    private final UserService userService;
    private final SessionService sessionService;

    public UserLogin(UserService userService, SessionService sessionService) {
        this.userService = userService;
        this.sessionService = sessionService;
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        if (Validation.handleCorsPreflight(exchange)) {
            return;
        }

        if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
            Validation.sendJson(exchange, 405, Validation.jsonMessage(false, "Method not allowed. Use POST."));
            return;
        }

        String path = exchange.getRequestURI().getPath();
        if (path.endsWith("/logout")) {
            handleLogout(exchange);
        } else {
            handleLogin(exchange);
        }
    }

    private void handleLogin(HttpExchange exchange) throws IOException {
        try {
            String rawBody = Validation.readRequestBody(exchange);
            Map<String, String> params = Validation.parseRequestBody(rawBody);

            String email = params.get("email");
            String password = params.get("password");

            User user = userService.loginUser(email, password);
            String token = sessionService.createUserSession(user.getEmail());

            String responseJson = "{"
                + "\"success\":true,"
                + "\"message\":\"Login successful.\","
                + "\"token\":\"" + Validation.escapeJson(token) + "\","
                + "\"user\":" + user.toJson()
                + "}";
            Validation.sendJson(exchange, 200, responseJson);
        } catch (IllegalArgumentException ex) {
            Validation.sendJson(exchange, 401, Validation.jsonMessage(false, ex.getMessage()));
        } catch (Exception ex) {
            Validation.sendJson(exchange, 500, Validation.jsonMessage(false, "Unexpected server error during login."));
        }
    }

    private void handleLogout(HttpExchange exchange) throws IOException {
        try {
            String rawBody = Validation.readRequestBody(exchange);
            Map<String, String> params = Validation.parseRequestBody(rawBody);
            String token = Validation.extractToken(exchange, params);

            if (token == null || !sessionService.invalidateUserSession(token)) {
                Validation.sendJson(exchange, 401, Validation.jsonMessage(false, "No active user session found for logout."));
                return;
            }

            Validation.sendJson(exchange, 200, Validation.jsonMessage(true, "User logged out successfully."));
        } catch (Exception ex) {
            Validation.sendJson(exchange, 500, Validation.jsonMessage(false, "Unexpected server error during logout."));
        }
    }
}
