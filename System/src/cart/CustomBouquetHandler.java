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
 * HTTP handler for Custom Bouquet Builder Backend Integration (Phase 3).
 * Calculates authoritative bouquet pricing in INR, saves custom bouquets to cart,
 * and validates selected stems/quantities/wrapping/ribbon/card options.
 *
 * Endpoints:
 *   GET    /api/bouquets/custom        - Customer views saved custom bouquets in cart (or pricing preview)
 *   POST   /api/bouquets/custom        - Calculate & add a custom bouquet to customer's backend cart
 *   DELETE /api/bouquets/custom?id=... - Remove a custom bouquet from customer's backend cart
 */
public class CustomBouquetHandler implements HttpHandler {

    private final CommerceService commerceService;
    private final SessionService sessionService;

    public CustomBouquetHandler(CommerceService commerceService, SessionService sessionService) {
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
                handleGetCustomBouquets(exchange);
                break;
            case "POST":
                handleAddOrPriceCustomBouquet(exchange);
                break;
            case "DELETE":
                handleDeleteCustomBouquet(exchange, query);
                break;
            default:
                Validation.sendJson(exchange, 405, Validation.jsonMessage(false, "Method not allowed."));
                break;
        }
    }

    private void handleGetCustomBouquets(HttpExchange exchange) throws IOException {
        String token = Validation.extractToken(exchange, null);
        String email = sessionService.getLoggedInUserEmail(token);
        if (email == null) {
            // Public pricing reference when not signed in
            Validation.sendJson(
                exchange,
                200,
                "{\"success\":true,\"authenticated\":false,\"message\":\"Provide customer token to view custom bouquets in cart.\"}"
            );
            return;
        }

        List<CustomBouquet> bouquets = commerceService.getCustomBouquetsInCart(email);
        StringBuilder arr = new StringBuilder("[");
        for (int i = 0; i < bouquets.size(); i++) {
            if (i > 0) arr.append(",");
            arr.append(bouquets.get(i).toJson());
        }
        arr.append("]");
        Validation.sendJson(
            exchange,
            200,
            "{\"success\":true,\"count\":" + bouquets.size() + ",\"bouquets\":" + arr + "}"
        );
    }

    private void handleAddOrPriceCustomBouquet(HttpExchange exchange) throws IOException {
        try {
            String rawBody = Validation.readRequestBody(exchange);
            Map<String, String> params = Validation.parseRequestBody(rawBody);

            String email = SystemValidation.requireCustomerEmail(exchange, sessionService, params);
            if (email == null) return;

            String stemsSpec = params.get("stems");
            String size = params.getOrDefault("size", "Medium");
            String wrapping = params.getOrDefault("wrapping", "Premium Wrapping");
            String ribbon = params.getOrDefault("ribbon", "Blush Pink");
            String greetingCard = params.getOrDefault("greetingCard", "None");
            String message = params.getOrDefault("message", "");
            int quantity = 1;
            if (Validation.isNotBlank(params.get("quantity"))) {
                Integer parsed = FlowerValidation.parseIntStrict(params.get("quantity"));
                if (parsed == null || parsed <= 0) {
                    Validation.sendJson(exchange, 400, Validation.jsonMessage(false, "Bouquet quantity must be at least 1."));
                    return;
                }
                quantity = parsed;
            }

            CustomBouquet created = commerceService.addCustomBouquetToCart(
                email, stemsSpec, size, wrapping, ribbon, greetingCard, message, quantity
            );
            Validation.sendJson(
                exchange,
                201,
                "{\"success\":true,\"message\":\"Custom bouquet saved to cart.\",\"bouquet\":" + created.toJson() + "}"
            );
        } catch (IllegalArgumentException ex) {
            Validation.sendJson(exchange, 400, Validation.jsonMessage(false, ex.getMessage()));
        } catch (Exception ex) {
            Validation.sendJson(exchange, 500, Validation.jsonMessage(false, "Unexpected error while saving custom bouquet."));
        }
    }

    private void handleDeleteCustomBouquet(HttpExchange exchange, Map<String, String> query) throws IOException {
        try {
            String rawBody = Validation.readRequestBody(exchange);
            Map<String, String> params = Validation.parseRequestBody(rawBody);
            String email = SystemValidation.requireCustomerEmail(exchange, sessionService, params);
            if (email == null) return;

            String bouquetId = FlowerValidation.resolveParam(query, params, "bouquetId", "id");
            if (bouquetId == null) {
                Validation.sendJson(exchange, 400, Validation.jsonMessage(false, "bouquetId is required."));
                return;
            }
            if (!commerceService.removeCustomBouquetFromCart(email, bouquetId)) {
                Validation.sendJson(exchange, 404, Validation.jsonMessage(false, "Custom bouquet not found in cart."));
                return;
            }
            Validation.sendJson(exchange, 200, Validation.jsonMessage(true, "Custom bouquet removed from cart."));
        } catch (Exception ex) {
            Validation.sendJson(exchange, 500, Validation.jsonMessage(false, "Unexpected error while removing custom bouquet."));
        }
    }
}
