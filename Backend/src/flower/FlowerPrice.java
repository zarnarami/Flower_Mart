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
 * HTTP handler for Flower Price Management (Functionality 7).
 * Handles setting/updating individual INR prices and calculating totals by quantity.
 *
 * Endpoints:
 *   GET      /api/flowers/prices          - Display all flower prices in INR (or ?flowerId=...&quantity=...)
 *   PUT|POST /api/flowers/prices          - Set or update a flower's individual price (Admin only)
 *   GET|POST /api/flowers/price/calculate - Calculate total price based on flowerId and quantity
 */
public class FlowerPrice implements HttpHandler {

    private final FlowerService flowerService;
    private final SessionService sessionService;

    public FlowerPrice(FlowerService flowerService, SessionService sessionService) {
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

        if (path.endsWith("/calculate")) {
            if (!"GET".equals(method) && !"POST".equals(method)) {
                Validation.sendJson(exchange, 405, Validation.jsonMessage(false, "Method not allowed. Use GET or POST."));
                return;
            }
            handleCalculatePrice(exchange, queryParams);
            return;
        }

        if (!path.equals("/api/flowers/prices") && !path.equals("/api/flowers/prices/")) {
            Validation.sendJson(exchange, 404, Validation.jsonMessage(false, "Unknown flower price endpoint."));
            return;
        }

        if ("GET".equals(method)) {
            handleGetPrices(exchange, queryParams);
        } else if ("PUT".equals(method) || "POST".equals(method)) {
            handleUpdatePrice(exchange, queryParams);
        } else {
            Validation.sendJson(exchange, 405, Validation.jsonMessage(false, "Method not allowed. Use GET, PUT, or POST."));
        }
    }

    private void handleGetPrices(HttpExchange exchange, Map<String, String> queryParams) throws IOException {
        String flowerId = FlowerValidation.resolveParam(queryParams, null, "flowerId", "id");
        if (flowerId != null) {
            Flower flower = flowerService.findFlower(flowerId);
            if (flower == null) {
                Validation.sendJson(exchange, 404, Validation.jsonMessage(false, "Flower not found."));
                return;
            }

            String qtyRaw = queryParams.get("quantity");
            if (Validation.isNotBlank(qtyRaw)) {
                Integer quantity = FlowerValidation.parseIntStrict(qtyRaw);
                if (quantity == null || quantity <= 0) {
                    Validation.sendJson(exchange, 400, Validation.jsonMessage(false, "Quantity must be a positive whole number."));
                    return;
                }
                double totalPrice = flowerService.calculateTotalPrice(flower.getFlowerId(), quantity);
                String responseJson = buildCalculatedPriceJson(flower, quantity, totalPrice);
                Validation.sendJson(exchange, 200, responseJson);
                return;
            }

            String responseJson = "{"
                + "\"success\":true,"
                + "\"priceItem\":" + toPriceJson(flower)
                + "}";
            Validation.sendJson(exchange, 200, responseJson);
            return;
        }

        List<Flower> flowers = flowerService.getAllFlowers(null);
        StringBuilder itemsJson = new StringBuilder("[");
        for (int i = 0; i < flowers.size(); i++) {
            if (i > 0) itemsJson.append(",");
            itemsJson.append(toPriceJson(flowers.get(i)));
        }
        itemsJson.append("]");

        String responseJson = "{"
            + "\"success\":true,"
            + "\"currency\":\"INR\","
            + "\"count\":" + flowers.size() + ","
            + "\"prices\":" + itemsJson
            + "}";
        Validation.sendJson(exchange, 200, responseJson);
    }

    private void handleUpdatePrice(HttpExchange exchange, Map<String, String> queryParams) throws IOException {
        try {
            String rawBody = Validation.readRequestBody(exchange);
            Map<String, String> params = Validation.parseRequestBody(rawBody);

            if (!FlowerValidation.requireAdmin(exchange, sessionService, params)) {
                return;
            }

            String flowerId = FlowerValidation.resolveParam(queryParams, params, "flowerId", "id");
            if (flowerId == null) {
                Validation.sendJson(exchange, 400, Validation.jsonMessage(false, "flowerId is required to update price."));
                return;
            }

            Double newPrice = FlowerValidation.parseDoubleStrict(
                FlowerValidation.resolveParam(queryParams, params, "price")
            );
            if (newPrice == null) {
                Validation.sendJson(exchange, 400, Validation.jsonMessage(false, "A valid numeric price in INR is required."));
                return;
            }

            Flower updated = flowerService.updateFlowerPrice(flowerId, newPrice);
            String responseJson = "{"
                + "\"success\":true,"
                + "\"message\":\"Flower price updated successfully.\","
                + "\"priceItem\":" + toPriceJson(updated)
                + "}";
            Validation.sendJson(exchange, 200, responseJson);
        } catch (IllegalArgumentException ex) {
            Validation.sendJson(exchange, 400, Validation.jsonMessage(false, ex.getMessage()));
        } catch (Exception ex) {
            Validation.sendJson(exchange, 500, Validation.jsonMessage(false, "Unexpected error while updating flower price."));
        }
    }

    private void handleCalculatePrice(HttpExchange exchange, Map<String, String> queryParams) throws IOException {
        try {
            String rawBody = "POST".equalsIgnoreCase(exchange.getRequestMethod())
                ? Validation.readRequestBody(exchange)
                : "";
            Map<String, String> bodyParams = Validation.parseRequestBody(rawBody);

            String flowerId = FlowerValidation.resolveParam(queryParams, bodyParams, "flowerId", "id");
            String qtyRaw = FlowerValidation.resolveParam(queryParams, bodyParams, "quantity", "qty");

            if (flowerId == null) {
                Validation.sendJson(exchange, 400, Validation.jsonMessage(false, "flowerId is required to calculate price."));
                return;
            }

            Integer quantity = FlowerValidation.parseIntStrict(qtyRaw);
            if (quantity == null || quantity <= 0) {
                Validation.sendJson(exchange, 400, Validation.jsonMessage(false, "Quantity must be a positive whole number."));
                return;
            }

            Flower flower = flowerService.findFlower(flowerId);
            if (flower == null) {
                Validation.sendJson(exchange, 404, Validation.jsonMessage(false, "Flower not found."));
                return;
            }

            double totalPrice = flowerService.calculateTotalPrice(flower.getFlowerId(), quantity);
            Validation.sendJson(exchange, 200, buildCalculatedPriceJson(flower, quantity, totalPrice));
        } catch (IllegalArgumentException ex) {
            Validation.sendJson(exchange, 400, Validation.jsonMessage(false, ex.getMessage()));
        } catch (Exception ex) {
            Validation.sendJson(exchange, 500, Validation.jsonMessage(false, "Unexpected error while calculating flower price."));
        }
    }

    private String toPriceJson(Flower flower) {
        return "{"
            + "\"flowerId\":\"" + Validation.escapeJson(flower.getFlowerId()) + "\","
            + "\"name\":\"" + Validation.escapeJson(flower.getName()) + "\","
            + "\"price\":" + flower.getPrice() + ","
            + "\"formattedPrice\":\"" + Validation.escapeJson(flower.getFormattedPrice()) + "\","
            + "\"currency\":\"INR\""
            + "}";
    }

    private String buildCalculatedPriceJson(Flower flower, int quantity, double totalPrice) {
        return "{"
            + "\"success\":true,"
            + "\"flowerId\":\"" + Validation.escapeJson(flower.getFlowerId()) + "\","
            + "\"name\":\"" + Validation.escapeJson(flower.getName()) + "\","
            + "\"unitPrice\":" + flower.getPrice() + ","
            + "\"formattedUnitPrice\":\"" + Validation.escapeJson(flower.getFormattedPrice()) + "\","
            + "\"quantity\":" + quantity + ","
            + "\"totalPrice\":" + totalPrice + ","
            + "\"formattedTotalPrice\":\"" + Validation.escapeJson(FlowerValidation.formatRupees(totalPrice)) + "\","
            + "\"currency\":\"INR\""
            + "}";
    }
}
