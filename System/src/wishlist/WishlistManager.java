package wishlist;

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
 * HTTP handler for Wishlist Management (Functionality 12).
 * Allows authenticated customers to add, remove, and view wishlist flowers.
 *
 * Endpoints:
 *   GET    /api/wishlist
 *   POST   /api/wishlist
 *   DELETE /api/wishlist?flowerId=...
 */
public class WishlistManager implements HttpHandler {

    private final CommerceService commerceService;
    private final SessionService sessionService;

    public WishlistManager(CommerceService commerceService, SessionService sessionService) {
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
                handleViewWishlist(exchange);
                break;
            case "POST":
                handleAddToWishlist(exchange);
                break;
            case "DELETE":
                handleRemoveFromWishlist(exchange, query);
                break;
            default:
                Validation.sendJson(exchange, 405, Validation.jsonMessage(false, "Method not allowed."));
                break;
        }
    }

    private void handleViewWishlist(HttpExchange exchange) throws IOException {
        String email = SystemValidation.requireCustomerEmail(exchange, sessionService, null);
        if (email == null) return;
        Validation.sendJson(exchange, 200, buildWishlistResponse(email, null));
    }

    private void handleAddToWishlist(HttpExchange exchange) throws IOException {
        try {
            String rawBody = Validation.readRequestBody(exchange);
            Map<String, String> params = Validation.parseRequestBody(rawBody);
            String email = SystemValidation.requireCustomerEmail(exchange, sessionService, params);
            if (email == null) return;

            String flowerRef = FlowerValidation.resolveParam(null, params, "flowerId", "flower");
            if (flowerRef == null) {
                Validation.sendJson(exchange, 400, Validation.jsonMessage(false, "flowerId is required."));
                return;
            }

            commerceService.addToWishlist(email, flowerRef);
            Validation.sendJson(exchange, 200, buildWishlistResponse(email, "Flower added to wishlist."));
        } catch (IllegalArgumentException ex) {
            Validation.sendJson(exchange, 400, Validation.jsonMessage(false, ex.getMessage()));
        } catch (Exception ex) {
            Validation.sendJson(exchange, 500, Validation.jsonMessage(false, "Unexpected error while updating wishlist."));
        }
    }

    private void handleRemoveFromWishlist(HttpExchange exchange, Map<String, String> query) throws IOException {
        try {
            String rawBody = Validation.readRequestBody(exchange);
            Map<String, String> params = Validation.parseRequestBody(rawBody);
            String email = SystemValidation.requireCustomerEmail(exchange, sessionService, params);
            if (email == null) return;

            String flowerRef = FlowerValidation.resolveParam(query, params, "flowerId", "id");
            if (flowerRef == null) {
                Validation.sendJson(exchange, 400, Validation.jsonMessage(false, "flowerId is required."));
                return;
            }

            if (!commerceService.removeFromWishlist(email, flowerRef)) {
                Validation.sendJson(exchange, 404, Validation.jsonMessage(false, "Flower was not in your wishlist."));
                return;
            }
            Validation.sendJson(exchange, 200, buildWishlistResponse(email, "Flower removed from wishlist."));
        } catch (Exception ex) {
            Validation.sendJson(exchange, 500, Validation.jsonMessage(false, "Unexpected error while removing from wishlist."));
        }
    }

    private String buildWishlistResponse(String email, String message) {
        List<WishlistItem> items = commerceService.getWishlist(email);
        StringBuilder itemsJson = new StringBuilder("[");
        for (int i = 0; i < items.size(); i++) {
            if (i > 0) itemsJson.append(",");
            itemsJson.append(items.get(i).toJson());
        }
        itemsJson.append("]");

        StringBuilder sb = new StringBuilder("{");
        sb.append("\"success\":true,");
        if (message != null) {
            sb.append("\"message\":\"").append(Validation.escapeJson(message)).append("\",");
        }
        sb.append("\"count\":").append(items.size()).append(",");
        sb.append("\"items\":").append(itemsJson);
        sb.append("}");
        return sb.toString();
    }
}
