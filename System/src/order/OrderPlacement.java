package order;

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
 * HTTP handler for Order Placement and Order Listing (Functionality 13).
 * Generates unique Order ID & Invoice Number, deducts stock, records payment, and triggers confirmation email.
 *
 * Endpoints:
 *   POST /api/orders        (or POST /api/orders/place) - Place order (Customer only)
 *   GET  /api/orders                                    - Customer views own orders; Admin views all orders
 */
public class OrderPlacement implements HttpHandler {

    private final CommerceService commerceService;
    private final SessionService sessionService;

    public OrderPlacement(CommerceService commerceService, SessionService sessionService) {
        this.commerceService = commerceService;
        this.sessionService = sessionService;
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        if (FlowerValidation.handleCorsPreflight(exchange)) {
            return;
        }

        String method = exchange.getRequestMethod().toUpperCase();
        if ("GET".equals(method)) {
            handleListOrders(exchange);
        } else if ("POST".equals(method)) {
            handlePlaceOrder(exchange);
        } else {
            Validation.sendJson(exchange, 405, Validation.jsonMessage(false, "Method not allowed. Use GET or POST."));
        }
    }

    private void handleListOrders(HttpExchange exchange) throws IOException {
        String caller = SystemValidation.requireCustomerOrAdmin(exchange, sessionService, null);
        if (caller == null) return;

        List<Order> orders = commerceService.getOrdersForCaller(caller);
        StringBuilder itemsJson = new StringBuilder("[");
        for (int i = 0; i < orders.size(); i++) {
            if (i > 0) itemsJson.append(",");
            itemsJson.append(orders.get(i).toJson());
        }
        itemsJson.append("]");

        String responseJson = "{"
            + "\"success\":true,"
            + "\"count\":" + orders.size() + ","
            + "\"orders\":" + itemsJson
            + "}";
        Validation.sendJson(exchange, 200, responseJson);
    }

    private void handlePlaceOrder(HttpExchange exchange) throws IOException {
        try {
            String rawBody = Validation.readRequestBody(exchange);
            Map<String, String> params = Validation.parseRequestBody(rawBody);
            String email = SystemValidation.requireCustomerEmail(exchange, sessionService, params);
            if (email == null) return;

            String addressId = params.get("addressId");
            String directAddress = params.get("deliveryAddress");
            String flowerId = params.get("flowerId");
            Integer quantity = Validation.isNotBlank(params.get("quantity"))
                ? FlowerValidation.parseIntStrict(params.get("quantity"))
                : null;
            if (Validation.isNotBlank(params.get("quantity")) && quantity == null) {
                Validation.sendJson(exchange, 400, Validation.jsonMessage(false, "Quantity must be a valid integer."));
                return;
            }

            String couponCode = params.get("couponCode");
            String paymentMethod = params.getOrDefault("paymentMethod", "COD");

            Order order = commerceService.placeOrder(
                email, addressId, directAddress, flowerId, quantity, couponCode, paymentMethod
            );

            String responseJson = "{"
                + "\"success\":true,"
                + "\"message\":\"Order placed successfully.\","
                + "\"order\":" + order.toJson()
                + "}";
            Validation.sendJson(exchange, 201, responseJson);
        } catch (IllegalArgumentException ex) {
            Validation.sendJson(exchange, 400, Validation.jsonMessage(false, ex.getMessage()));
        } catch (Exception ex) {
            Validation.sendJson(exchange, 500, Validation.jsonMessage(false, "Unexpected error while placing order."));
        }
    }
}
