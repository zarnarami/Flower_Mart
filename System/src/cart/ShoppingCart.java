package cart;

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
 * HTTP handler for Shopping Cart Management (Functionality 11).
 * Customers can add flowers, update quantity, remove flowers, and view total price in INR.
 *
 * Endpoints:
 *   GET    /api/cart        - View cart items & total price
 *   POST   /api/cart        - Add flower to cart
 *   PUT    /api/cart        - Update flower quantity in cart
 *   DELETE /api/cart        - Remove flower from cart (or ?clear=true)
 */
public class ShoppingCart implements HttpHandler {

    private final CommerceService commerceService;
    private final SessionService sessionService;

    public ShoppingCart(CommerceService commerceService, SessionService sessionService) {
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
            case "GET":
                handleViewCart(exchange);
                break;
            case "POST":
                handleAddToCart(exchange);
                break;
            case "PUT":
                handleUpdateCart(exchange);
                break;
            case "DELETE":
                handleRemoveFromCart(exchange, query);
                break;
            default:
                Validation.sendJson(exchange, 405, Validation.jsonMessage(false, "Method not allowed."));
                break;
        }
    }

    private void handleViewCart(HttpExchange exchange) throws IOException {
        String email = SystemValidation.requireCustomerEmail(exchange, sessionService, null);
        if (email == null) return;
        Validation.sendJson(exchange, 200, buildCartResponse(email, null));
    }

    private void handleAddToCart(HttpExchange exchange) throws IOException {
        try {
            String rawBody = Validation.readRequestBody(exchange);
            Map<String, String> params = Validation.parseRequestBody(rawBody);
            String email = SystemValidation.requireCustomerEmail(exchange, sessionService, params);
            if (email == null) return;

            String flowerRef = FlowerValidation.resolveParam(null, params, "flowerId", "flower");
            Integer quantity = FlowerValidation.parseIntStrict(params.getOrDefault("quantity", "1"));
            if (flowerRef == null || quantity == null) {
                Validation.sendJson(exchange, 400, Validation.jsonMessage(false, "flowerId and valid integer quantity are required."));
                return;
            }

            commerceService.addToCart(email, flowerRef, quantity);
            Validation.sendJson(exchange, 200, buildCartResponse(email, "Flower added to cart."));
        } catch (IllegalArgumentException ex) {
            Validation.sendJson(exchange, 400, Validation.jsonMessage(false, ex.getMessage()));
        } catch (Exception ex) {
            Validation.sendJson(exchange, 500, Validation.jsonMessage(false, "Unexpected error while adding to cart."));
        }
    }

    private void handleUpdateCart(HttpExchange exchange) throws IOException {
        try {
            String rawBody = Validation.readRequestBody(exchange);
            Map<String, String> params = Validation.parseRequestBody(rawBody);
            String email = SystemValidation.requireCustomerEmail(exchange, sessionService, params);
            if (email == null) return;

            String flowerRef = FlowerValidation.resolveParam(null, params, "flowerId", "flower");
            Integer quantity = FlowerValidation.parseIntStrict(params.get("quantity"));
            if (flowerRef == null || quantity == null) {
                Validation.sendJson(exchange, 400, Validation.jsonMessage(false, "flowerId and valid integer quantity are required."));
                return;
            }

            commerceService.updateCartQuantity(email, flowerRef, quantity);
            String msg = quantity <= 0 ? "Flower removed from cart." : "Cart quantity updated.";
            Validation.sendJson(exchange, 200, buildCartResponse(email, msg));
        } catch (IllegalArgumentException ex) {
            Validation.sendJson(exchange, 400, Validation.jsonMessage(false, ex.getMessage()));
        } catch (Exception ex) {
            Validation.sendJson(exchange, 500, Validation.jsonMessage(false, "Unexpected error while updating cart."));
        }
    }

    private void handleRemoveFromCart(HttpExchange exchange, Map<String, String> query) throws IOException {
        try {
            String rawBody = Validation.readRequestBody(exchange);
            Map<String, String> params = Validation.parseRequestBody(rawBody);
            String email = SystemValidation.requireCustomerEmail(exchange, sessionService, params);
            if (email == null) return;

            if ("true".equalsIgnoreCase(query.get("clear"))) {
                commerceService.clearCart(email);
                Validation.sendJson(exchange, 200, buildCartResponse(email, "Cart cleared successfully."));
                return;
            }

            String flowerRef = FlowerValidation.resolveParam(query, params, "flowerId", "id");
            if (flowerRef == null) {
                Validation.sendJson(exchange, 400, Validation.jsonMessage(false, "flowerId is required to remove item from cart."));
                return;
            }

            if (!commerceService.removeFromCart(email, flowerRef)) {
                Validation.sendJson(exchange, 404, Validation.jsonMessage(false, "Flower was not found in your cart."));
                return;
            }
            Validation.sendJson(exchange, 200, buildCartResponse(email, "Flower removed from cart."));
        } catch (Exception ex) {
            Validation.sendJson(exchange, 500, Validation.jsonMessage(false, "Unexpected error while removing from cart."));
        }
    }

    private String buildCartResponse(String email, String message) {
        List<CartItem> items = commerceService.getCartItems(email);
        List<CustomBouquet> customBouquets = commerceService.getCustomBouquetsInCart(email);
        double total = commerceService.calculateCartTotal(email);
        int totalQty = 0;
        StringBuilder itemsJson = new StringBuilder("[");
        for (int i = 0; i < items.size(); i++) {
            if (i > 0) itemsJson.append(",");
            itemsJson.append(items.get(i).toJson());
            totalQty += items.get(i).getQuantity();
        }
        itemsJson.append("]");

        StringBuilder bouquetsJson = new StringBuilder("[");
        for (int i = 0; i < customBouquets.size(); i++) {
            if (i > 0) bouquetsJson.append(",");
            bouquetsJson.append(customBouquets.get(i).toJson());
            totalQty += customBouquets.get(i).getQuantity();
        }
        bouquetsJson.append("]");

        StringBuilder sb = new StringBuilder("{");
        sb.append("\"success\":true,");
        if (message != null) {
            sb.append("\"message\":\"").append(Validation.escapeJson(message)).append("\",");
        }
        sb.append("\"itemCount\":").append(items.size()).append(",");
        sb.append("\"customBouquetCount\":").append(customBouquets.size()).append(",");
        sb.append("\"totalQuantity\":").append(totalQty).append(",");
        sb.append("\"totalPrice\":").append(total).append(",");
        sb.append("\"formattedTotalPrice\":\"").append(Validation.escapeJson(FlowerValidation.formatRupees(total))).append("\",");
        sb.append("\"currency\":\"INR\",");
        sb.append("\"items\":").append(itemsJson).append(",");
        sb.append("\"customBouquets\":").append(bouquetsJson);
        sb.append("}");
        return sb.toString();
    }
}
