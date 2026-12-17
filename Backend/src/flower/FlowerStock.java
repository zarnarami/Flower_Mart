package flower;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import service.FlowerService;
import service.SessionService;
import util.FlowerValidation;
import util.Validation;

/**
 * HTTP handler for Flower Stock Management (Functionality 8).
 * Tracks available quantities, adding/updating stock, order reduction,
 * and automatic "Out of Stock" status when quantity reaches zero.
 *
 * Endpoints:
 *   GET  /api/flowers/stock        - Display available stock and status (or ?flowerId=...)
 *   PUT  /api/flowers/stock        - Update/set exact available stock quantity (Admin only)
 *   POST /api/flowers/stock/add    - Add stock quantity to existing inventory (Admin only)
 *   POST /api/flowers/stock/reduce - Reduce stock quantity on order (Admin only)
 */
public class FlowerStock implements HttpHandler {

    private final FlowerService flowerService;
    private final SessionService sessionService;

    public FlowerStock(FlowerService flowerService, SessionService sessionService) {
        this.flowerService = flowerService;
        this.sessionService = sessionService;
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        if (FlowerValidation.handleCorsPreflight(exchange)) {
            return;
        }

        String path = exchange.getRequestURI().getPath();
        String method = exchange.getRequestMethod().toUpperCase();
        Map<String, String> queryParams = FlowerValidation.parseQueryParams(exchange.getRequestURI().getRawQuery());

        if (path.endsWith("/add")) {
            if (!"POST".equals(method)) {
                Validation.sendJson(exchange, 405, Validation.jsonMessage(false, "Method not allowed. Use POST."));
                return;
            }
            handleStockMutation(exchange, queryParams, "ADD");
            return;
        }

        if (path.endsWith("/reduce")) {
            if (!"POST".equals(method)) {
                Validation.sendJson(exchange, 405, Validation.jsonMessage(false, "Method not allowed. Use POST."));
                return;
            }
            handleStockMutation(exchange, queryParams, "REDUCE");
            return;
        }

        if (!path.equals("/api/flowers/stock") && !path.equals("/api/flowers/stock/")) {
            Validation.sendJson(exchange, 404, Validation.jsonMessage(false, "Unknown flower stock endpoint."));
            return;
        }

        if ("GET".equals(method)) {
            handleGetStock(exchange, queryParams);
        } else if ("PUT".equals(method) || "POST".equals(method)) {
            handleStockMutation(exchange, queryParams, "SET");
        } else {
            Validation.sendJson(exchange, 405, Validation.jsonMessage(false, "Method not allowed."));
        }
    }

    private void handleGetStock(HttpExchange exchange, Map<String, String> queryParams) throws IOException {
        String flowerId = FlowerValidation.resolveParam(queryParams, null, "flowerId", "id");
        if (flowerId != null) {
            Flower flower = flowerService.findFlower(flowerId);
            if (flower == null) {
                Validation.sendJson(exchange, 404, Validation.jsonMessage(false, "Flower not found."));
                return;
            }
            String responseJson = "{"
                + "\"success\":true,"
                + "\"stockItem\":" + toStockJson(flower)
                + "}";
            Validation.sendJson(exchange, 200, responseJson);
            return;
        }

        List<Flower> flowers = flowerService.getAllFlowers(null);
        StringBuilder itemsJson = new StringBuilder("[");
        for (int i = 0; i < flowers.size(); i++) {
            if (i > 0) itemsJson.append(",");
            itemsJson.append(toStockJson(flowers.get(i)));
        }
        itemsJson.append("]");

        String responseJson = "{"
            + "\"success\":true,"
            + "\"count\":" + flowers.size() + ","
            + "\"stock\":" + itemsJson
            + "}";
        Validation.sendJson(exchange, 200, responseJson);
    }

    private void handleStockMutation(HttpExchange exchange, Map<String, String> queryParams, String action) throws IOException {
        try {
            String rawBody = Validation.readRequestBody(exchange);
            Map<String, String> params = Validation.parseRequestBody(rawBody);

            if (!FlowerValidation.requireAdmin(exchange, sessionService, params)) {
                return;
            }

            String flowerId = FlowerValidation.resolveParam(queryParams, params, "flowerId", "id");
            if (flowerId == null) {
                Validation.sendJson(exchange, 400, Validation.jsonMessage(false, "flowerId is required."));
                return;
            }

            Integer quantity = FlowerValidation.parseIntStrict(
                FlowerValidation.resolveParam(queryParams, params, "quantity", "stockQuantity")
            );
            if (quantity == null) {
                Validation.sendJson(exchange, 400, Validation.jsonMessage(false, "A valid whole-number quantity is required."));
                return;
            }

            Flower updated;
            String message;
            if ("ADD".equals(action)) {
                updated = flowerService.addStock(flowerId, quantity);
                message = "Stock added successfully.";
            } else if ("REDUCE".equals(action)) {
                updated = flowerService.reduceStock(flowerId, quantity);
                message = "Stock reduced successfully.";
            } else {
                updated = flowerService.updateStock(flowerId, quantity);
                message = "Stock quantity updated successfully.";
            }

            String responseJson = "{"
                + "\"success\":true,"
                + "\"message\":\"" + Validation.escapeJson(message) + "\","
                + "\"stockItem\":" + toStockJson(updated)
                + "}";
            Validation.sendJson(exchange, 200, responseJson);
        } catch (IllegalArgumentException ex) {
            Validation.sendJson(exchange, 400, Validation.jsonMessage(false, ex.getMessage()));
        } catch (Exception ex) {
            Validation.sendJson(exchange, 500, Validation.jsonMessage(false, "Unexpected error while updating flower stock."));
        }
    }

    private String toStockJson(Flower flower) {
        return "{"
            + "\"flowerId\":\"" + Validation.escapeJson(flower.getFlowerId()) + "\","
            + "\"name\":\"" + Validation.escapeJson(flower.getName()) + "\","
            + "\"stockQuantity\":" + flower.getStockQuantity() + ","
            + "\"stockStatus\":\"" + Validation.escapeJson(flower.getStockStatus()) + "\","
            + "\"inStock\":" + (flower.getStockQuantity() > 0)
            + "}";
    }
}
