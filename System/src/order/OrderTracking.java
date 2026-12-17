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
 * HTTP handler for Order Tracking (Functionality 14).
 *
 * Endpoints:
 *   GET /api/orders/track?orderId=... - Track order status by Order ID (Customer owner or Admin)
 *   PUT /api/orders/track             - Update order fulfillment status (Admin only)
 */
public class OrderTracking implements HttpHandler {

    private final CommerceService commerceService;
    private final SessionService sessionService;

    public OrderTracking(CommerceService commerceService, SessionService sessionService) {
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

        if ("GET".equals(method)) {
            handleTrackOrder(exchange, query);
        } else if ("PUT".equals(method) || "POST".equals(method)) {
            handleUpdateStatus(exchange, query);
        } else {
            Validation.sendJson(exchange, 405, Validation.jsonMessage(false, "Method not allowed."));
        }
    }

    private void handleTrackOrder(HttpExchange exchange, Map<String, String> query) throws IOException {
        String caller = SystemValidation.requireCustomerOrAdmin(exchange, sessionService, null);
        if (caller == null) return;

        String orderId = FlowerValidation.resolveParam(query, null, "orderId", "id");
        if (orderId == null) {
            Validation.sendJson(exchange, 400, Validation.jsonMessage(false, "orderId is required to track an order."));
            return;
        }

        Order order = commerceService.getOrderById(orderId);
        if (order == null) {
            Validation.sendJson(exchange, 404, Validation.jsonMessage(false, "Order not found."));
            return;
        }
        if (!"ADMIN".equals(caller) && !order.getUserEmail().equalsIgnoreCase(caller)) {
            Validation.sendJson(exchange, 403, Validation.jsonMessage(false, "Access denied: you can track only your own orders."));
            return;
        }

        String responseJson = "{"
            + "\"success\":true,"
            + "\"orderId\":\"" + Validation.escapeJson(order.getOrderId()) + "\","
            + "\"status\":\"" + Validation.escapeJson(order.getStatus()) + "\","
            + "\"paymentStatus\":\"" + Validation.escapeJson(order.getPaymentStatus()) + "\","
            + "\"invoiceNumber\":\"" + Validation.escapeJson(order.getInvoiceNumber()) + "\","
            + "\"order\":" + order.toJson()
            + "}";
        Validation.sendJson(exchange, 200, responseJson);
    }

    private void handleUpdateStatus(HttpExchange exchange, Map<String, String> query) throws IOException {
        try {
            String rawBody = Validation.readRequestBody(exchange);
            Map<String, String> params = Validation.parseRequestBody(rawBody);
            if (!SystemValidation.requireAdmin(exchange, sessionService, params)) return;

            String orderId = FlowerValidation.resolveParam(query, params, "orderId", "id");
            String status = params.get("status");
            if (orderId == null || !Validation.isNotBlank(status)) {
                Validation.sendJson(exchange, 400, Validation.jsonMessage(false, "orderId and status are required."));
                return;
            }

            Order updated = commerceService.updateOrderStatus(orderId, status);
            String responseJson = "{"
                + "\"success\":true,"
                + "\"message\":\"Order tracking status updated.\","
                + "\"order\":" + updated.toJson()
                + "}";
            Validation.sendJson(exchange, 200, responseJson);
        } catch (IllegalArgumentException ex) {
            Validation.sendJson(exchange, 400, Validation.jsonMessage(false, ex.getMessage()));
        } catch (Exception ex) {
            Validation.sendJson(exchange, 500, Validation.jsonMessage(false, "Unexpected error while updating order status."));
        }
    }
}
