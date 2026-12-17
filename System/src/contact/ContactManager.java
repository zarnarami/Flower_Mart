package contact;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import service.CommerceService;
import service.SessionService;
import util.FlowerValidation;
import util.SystemValidation;
import util.Validation;

/**
 * HTTP handler for Contact Form Management (Functionality 20).
 *
 * Endpoints:
 *   POST /api/contact - Submit contact inquiry (name, email, subject, message)
 *   GET  /api/contact - View stored contact inquiries (Admin only)
 *   PUT  /api/contact - Update message status (Admin only)
 */
public class ContactManager implements HttpHandler {

    private final CommerceService commerceService;
    private final SessionService sessionService;

    public ContactManager(CommerceService commerceService, SessionService sessionService) {
        this.commerceService = commerceService;
        this.sessionService = sessionService;
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        if (FlowerValidation.handleCorsPreflight(exchange)) {
            return;
        }

        String method = exchange.getRequestMethod().toUpperCase();
        Map<String, String> query = FlowerValidation.parseQueryParams(exchange.getRequestURI().getRawQuery());

        switch (method) {
            case "POST":
                handleSubmit(exchange);
                break;
            case "GET":
                handleListMessages(exchange);
                break;
            case "PUT":
                handleUpdateStatus(exchange, query);
                break;
            default:
                Validation.sendJson(exchange, 405, Validation.jsonMessage(false, "Method not allowed."));
                break;
        }
    }

    private void handleSubmit(HttpExchange exchange) throws IOException {
        try {
            String rawBody = Validation.readRequestBody(exchange);
            Map<String, String> params = Validation.parseRequestBody(rawBody);

            ContactMessage saved = commerceService.submitContactMessage(
                params.get("name"),
                params.get("email"),
                params.get("subject"),
                params.get("message")
            );
            Validation.sendJson(
                exchange,
                201,
                "{\"success\":true,\"message\":\"Thank you for contacting Flower Mart. Your message has been received.\",\"contactMessage\":" + saved.toJson() + "}"
            );
        } catch (IllegalArgumentException ex) {
            Validation.sendJson(exchange, 400, Validation.jsonMessage(false, ex.getMessage()));
        } catch (Exception ex) {
            Validation.sendJson(exchange, 500, Validation.jsonMessage(false, "Unexpected error while submitting contact form."));
        }
    }

    private void handleListMessages(HttpExchange exchange) throws IOException {
        if (!SystemValidation.requireAdmin(exchange, sessionService, null)) return;

        List<ContactMessage> list = commerceService.getAllContactMessages();
        StringBuilder arr = new StringBuilder("[");
        for (int i = 0; i < list.size(); i++) {
            if (i > 0) arr.append(",");
            arr.append(list.get(i).toJson());
        }
        arr.append("]");

        Validation.sendJson(
            exchange,
            200,
            "{\"success\":true,\"count\":" + list.size() + ",\"messages\":" + arr + "}"
        );
    }

    private void handleUpdateStatus(HttpExchange exchange, Map<String, String> query) throws IOException {
        try {
            String rawBody = Validation.readRequestBody(exchange);
            Map<String, String> params = Validation.parseRequestBody(rawBody);
            if (!SystemValidation.requireAdmin(exchange, sessionService, params)) return;

            String messageId = FlowerValidation.resolveParam(query, params, "messageId", "id");
            String status = params.get("status");
            if (messageId == null || !Validation.isNotBlank(status)) {
                Validation.sendJson(exchange, 400, Validation.jsonMessage(false, "messageId and status are required."));
                return;
            }

            ContactMessage updated = commerceService.updateContactMessageStatus(messageId, status);
            Validation.sendJson(
                exchange,
                200,
                "{\"success\":true,\"message\":\"Contact message status updated.\",\"contactMessage\":" + updated.toJson() + "}"
            );
        } catch (IllegalArgumentException ex) {
            Validation.sendJson(exchange, 400, Validation.jsonMessage(false, ex.getMessage()));
        } catch (Exception ex) {
            Validation.sendJson(exchange, 500, Validation.jsonMessage(false, "Unexpected error while updating contact message."));
        }
    }
}
