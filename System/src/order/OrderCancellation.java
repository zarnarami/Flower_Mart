package order;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import java.io.IOException;
import java.util.Map;
import service.CommerceService;
import service.SessionService;
import util.FlowerValidation;
import util.SystemValidation;
import util.Validation;

/**
 * HTTP handler for Order Cancellation (Functionality 15).
 * Cancels eligible orders and automatically restores ordered flower stock.
 *
 * Endpoint:
 *   POST|PUT /api/orders/cancel
 */
public class OrderCancellation implements HttpHandler {

    private final CommerceService commerceService;
    private final SessionService sessionService;

    public OrderCancellation(CommerceService commerceService, SessionService sessionService) {
        this.commerceService = commerceService;
        this.sessionService = sessionService;
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        if (FlowerValidation.handleCorsPreflight(exchange)) {
            return;
        }

        String method = exchange.getRequestMethod().toUpperCase();
        if (!"POST".equals(method) && !"PUT".equals(method)) {
            Validation.sendJson(exchange, 405, Validation.jsonMessage(false, "Method not allowed. Use POST or PUT."));
            return;
        }

        try {
            Map<String, String> query = FlowerValidation.parseQueryParams(exchange.getRequestURI().getRawQuery());
            String rawBody = Validation.readRequestBody(exchange);
            Map<String, String> params = Validation.parseRequestBody(rawBody);

            String caller = SystemValidation.requireCustomerOrAdmin(exchange, sessionService, params);
            if (caller == null) return;

            String orderId = FlowerValidation.resolveParam(query, params, "orderId", "id");
            if (orderId == null) {
                Validation.sendJson(exchange, 400, Validation.jsonMessage(false, "orderId is required to cancel an order."));
                return;
            }

            Order cancelled = commerceService.cancelOrder(orderId, caller);
            String responseJson = "{"
                + "\"success\":true,"
                + "\"message\":\"Order cancelled and flower stock restored.\","
                + "\"order\":" + cancelled.toJson()
                + "}";
            Validation.sendJson(exchange, 200, responseJson);
        } catch (SecurityException ex) {
            Validation.sendJson(exchange, 403, Validation.jsonMessage(false, ex.getMessage()));
        } catch (IllegalArgumentException ex) {
            Validation.sendJson(exchange, 400, Validation.jsonMessage(false, ex.getMessage()));
        } catch (Exception ex) {
            Validation.sendJson(exchange, 500, Validation.jsonMessage(false, "Unexpected error while cancelling order."));
        }
    }
}
