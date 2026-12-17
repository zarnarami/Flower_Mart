package notification;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import service.SessionService;
import util.FlowerValidation;
import util.SystemValidation;
import util.Validation;

/**
 * HTTP handler for Email Notification inspection and config status (Functionality 21).
 *
 * Endpoint:
 *   GET /api/notifications?orderId=... - Customer views own order notifications; Admin views all
 */
public class NotificationHandler implements HttpHandler {

    private final EmailService emailService;
    private final SessionService sessionService;

    public NotificationHandler(EmailService emailService, SessionService sessionService) {
        this.emailService = emailService;
        this.sessionService = sessionService;
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        if (FlowerValidation.handleCorsPreflight(exchange)) {
            return;
        }
        if (!"GET".equalsIgnoreCase(exchange.getRequestMethod())) {
            Validation.sendJson(exchange, 405, Validation.jsonMessage(false, "Method not allowed. Use GET."));
            return;
        }

        String caller = SystemValidation.requireCustomerOrAdmin(exchange, sessionService, null);
        if (caller == null) return;

        Map<String, String> query = FlowerValidation.parseQueryParams(exchange.getRequestURI().getRawQuery());
        String orderId = query.get("orderId");
        String userFilter = "ADMIN".equals(caller) ? null : caller;

        List<EmailNotification> list = emailService.getNotificationsForUser(userFilter, orderId);
        StringBuilder arr = new StringBuilder("[");
        for (int i = 0; i < list.size(); i++) {
            if (i > 0) arr.append(",");
            arr.append(list.get(i).toJson());
        }
        arr.append("]");

        String responseJson = "{"
            + "\"success\":true,"
            + "\"emailEnabled\":" + emailService.isEmailEnabled() + ","
            + "\"deliveryMode\":\"" + Validation.escapeJson(emailService.getDeliveryMode()) + "\","
            + "\"senderEmail\":\"" + Validation.escapeJson(emailService.getSenderEmail()) + "\","
            + "\"count\":" + list.size() + ","
            + "\"notifications\":" + arr
            + "}";
        Validation.sendJson(exchange, 200, responseJson);
    }
}
