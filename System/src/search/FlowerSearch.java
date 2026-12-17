package search;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import flower.Flower;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import service.CommerceService;
import util.FlowerValidation;
import util.Validation;

/**
 * HTTP handler for Flower Search Functionality (Functionality 9).
 * Supports searching flowers by name and/or category.
 *
 * Endpoint:
 *   GET /api/search?q=...&name=...&category=...
 */
public class FlowerSearch implements HttpHandler {

    private final CommerceService commerceService;

    public FlowerSearch(CommerceService commerceService) {
        this.commerceService = commerceService;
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

        Map<String, String> query = FlowerValidation.parseQueryParams(exchange.getRequestURI().getRawQuery());
        String nameQuery = FlowerValidation.resolveParam(query, null, "q", "name", "keyword");
        String categoryQuery = FlowerValidation.resolveParam(query, null, "category", "categoryId");

        List<Flower> results = commerceService.searchFlowers(nameQuery, categoryQuery);
        StringBuilder itemsJson = new StringBuilder("[");
        for (int i = 0; i < results.size(); i++) {
            if (i > 0) itemsJson.append(",");
            itemsJson.append(results.get(i).toJson());
        }
        itemsJson.append("]");

        String responseJson = "{"
            + "\"success\":true,"
            + "\"count\":" + results.size() + ","
            + "\"query\":\"" + Validation.escapeJson(nameQuery == null ? "" : nameQuery) + "\","
            + "\"category\":\"" + Validation.escapeJson(categoryQuery == null ? "" : categoryQuery) + "\","
            + "\"flowers\":" + itemsJson
            + "}";
        Validation.sendJson(exchange, 200, responseJson);
    }
}
