package user;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import java.io.IOException;
import java.util.Map;
import notification.EmailService;
import service.UserService;
import util.Validation;

/**
 * HTTP handler for Customer Registration.
 * Endpoint: POST /api/users/register
 */
public class UserRegistration implements HttpHandler {

    private final UserService userService;
    private EmailService emailService;

    public UserRegistration(UserService userService) {
        this.userService = userService;
    }

    public void setEmailService(EmailService emailService) {
        this.emailService = emailService;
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

        try {
            String rawBody = Validation.readRequestBody(exchange);
            Map<String, String> params = Validation.parseRequestBody(rawBody);

            String name = params.get("name");
            String email = params.get("email");
            String phone = params.get("phone");
            String password = params.get("password");

            User registered = userService.registerUser(name, email, phone, password);
            if (emailService != null) {
                emailService.sendRegistrationConfirmation(registered.getEmail(), registered.getName());
            }

            String responseJson = "{"
                + "\"success\":true,"
                + "\"message\":\"User registered successfully.\","
                + "\"user\":" + registered.toJson()
                + "}";
            Validation.sendJson(exchange, 201, responseJson);
        } catch (IllegalArgumentException ex) {
            Validation.sendJson(exchange, 400, Validation.jsonMessage(false, ex.getMessage()));
        } catch (Exception ex) {
            Validation.sendJson(exchange, 500, Validation.jsonMessage(false, "Unexpected server error during registration."));
        }
    }
}
