package filter;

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
 * HTTP handler for Flower Filter Functionality (Functionality 10).
 * Filters by flower category, price range, availability/stock, and price sort order.
 *
 * Endpoint:
 *   GET /api/filter?category=...&minPrice=...&maxPrice=...&inStock=true|false&minStock=...&sort=price_asc|price_desc
 */
public class FlowerFilter implements HttpHandler {

    private final CommerceService commerceService;

    public FlowerFilter(CommerceService commerceService) {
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

        try {
            Map<String, String> query = FlowerValidation.parseQueryParams(exchange.getRequestURI().getRawQuery());

            String category = FlowerValidation.resolveParam(query, null, "category", "categoryId");
            String minPriceRaw = query.get("minPrice");
            String maxPriceRaw = query.get("maxPrice");
            String inStockRaw = query.get("inStock");
            String minStockRaw = query.get("minStock");
            String sortBy = query.get("sort");

            Double minPrice = Validation.isNotBlank(minPriceRaw) ? FlowerValidation.parseDoubleStrict(minPriceRaw) : null;
            if (Validation.isNotBlank(minPriceRaw) && (minPrice == null || minPrice < 0)) {
                Validation.sendJson(exchange, 400, Validation.jsonMessage(false, "minPrice must be a non-negative number."));
                return;
            }

            Double maxPrice = Validation.isNotBlank(maxPriceRaw) ? FlowerValidation.parseDoubleStrict(maxPriceRaw) : null;
            if (Validation.isNotBlank(maxPriceRaw) && (maxPrice == null || maxPrice < 0)) {
                Validation.sendJson(exchange, 400, Validation.jsonMessage(false, "maxPrice must be a non-negative number."));
                return;
            }

            Boolean inStockOnly = null;
            if (Validation.isNotBlank(inStockRaw)) {
                if (!"true".equalsIgnoreCase(inStockRaw.trim()) && !"false".equalsIgnoreCase(inStockRaw.trim())) {
                    Validation.sendJson(exchange, 400, Validation.jsonMessage(false, "inStock must be true or false."));
                    return;
                }
                inStockOnly = Boolean.parseBoolean(inStockRaw.trim());
            }

            Integer minStock = Validation.isNotBlank(minStockRaw) ? FlowerValidation.parseIntStrict(minStockRaw) : null;
            if (Validation.isNotBlank(minStockRaw) && (minStock == null || minStock < 0)) {
                Validation.sendJson(exchange, 400, Validation.jsonMessage(false, "minStock must be a non-negative integer."));
                return;
            }

            List<Flower> results = commerceService.filterFlowers(category, minPrice, maxPrice, inStockOnly, minStock, sortBy);
            StringBuilder itemsJson = new StringBuilder("[");
            for (int i = 0; i < results.size(); i++) {
                if (i > 0) itemsJson.append(",");
                itemsJson.append(results.get(i).toJson());
            }
            itemsJson.append("]");

            String responseJson = "{"
                + "\"success\":true,"
                + "\"count\":" + results.size() + ","
                + "\"flowers\":" + itemsJson
                + "}";
            Validation.sendJson(exchange, 200, responseJson);
        } catch (IllegalArgumentException ex) {
            Validation.sendJson(exchange, 400, Validation.jsonMessage(false, ex.getMessage()));
        } catch (Exception ex) {
            Validation.sendJson(exchange, 500, Validation.jsonMessage(false, "Unexpected error while filtering flowers."));
        }
    }
}
