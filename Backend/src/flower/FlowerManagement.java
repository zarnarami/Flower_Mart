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
 * HTTP handler for Flower Management (Functionality 5).
 *
 * Endpoints:
 *   GET    /api/flowers                 - Display all available flowers (or ?id=... / ?category=...)
 *   POST   /api/flowers                 - Add a new flower (Admin only)
 *   PUT    /api/flowers                 - Edit existing flower details (Admin only)
 *   DELETE /api/flowers                 - Delete a flower (Admin only)
 *   POST|PUT /api/flowers/assign-category - Assign a flower to a category (Admin only)
 */
public class FlowerManagement implements HttpHandler {

    private final FlowerService flowerService;
    private final SessionService sessionService;

    public FlowerManagement(FlowerService flowerService, SessionService sessionService) {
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

        if (path.endsWith("/assign-category")) {
            if (!"POST".equals(method) && !"PUT".equals(method)) {
                Validation.sendJson(exchange, 405, Validation.jsonMessage(false, "Method not allowed. Use POST or PUT."));
                return;
            }
            handleAssignCategory(exchange, queryParams);
            return;
        }

        if (!path.equals("/api/flowers") && !path.equals("/api/flowers/")) {
            Validation.sendJson(exchange, 404, Validation.jsonMessage(false, "Unknown flower endpoint."));
            return;
        }

        switch (method) {
            case "GET":
                handleGetFlowers(exchange, queryParams);
                break;
            case "POST":
                handleAddFlower(exchange);
                break;
            case "PUT":
                handleEditFlower(exchange, queryParams);
                break;
            case "DELETE":
                handleDeleteFlower(exchange, queryParams);
                break;
            default:
                Validation.sendJson(exchange, 405, Validation.jsonMessage(false, "Method not allowed."));
                break;
        }
    }

    private void handleGetFlowers(HttpExchange exchange, Map<String, String> queryParams) throws IOException {
        String flowerId = FlowerValidation.resolveParam(queryParams, null, "flowerId", "id");
        if (flowerId != null) {
            Flower flower = flowerService.findFlower(flowerId);
            if (flower == null) {
                Validation.sendJson(exchange, 404, Validation.jsonMessage(false, "Flower not found."));
                return;
            }
            String responseJson = "{"
                + "\"success\":true,"
                + "\"flower\":" + flower.toJson()
                + "}";
            Validation.sendJson(exchange, 200, responseJson);
            return;
        }

        String categoryFilter = FlowerValidation.resolveParam(queryParams, null, "categoryId", "category");
        List<Flower> flowers = flowerService.getAllFlowers(categoryFilter);

        StringBuilder itemsJson = new StringBuilder("[");
        for (int i = 0; i < flowers.size(); i++) {
            if (i > 0) itemsJson.append(",");
            itemsJson.append(flowers.get(i).toJson());
        }
        itemsJson.append("]");

        String responseJson = "{"
            + "\"success\":true,"
            + "\"count\":" + flowers.size() + ","
            + "\"flowers\":" + itemsJson
            + "}";
        Validation.sendJson(exchange, 200, responseJson);
    }

    private void handleAddFlower(HttpExchange exchange) throws IOException {
        try {
            String rawBody = Validation.readRequestBody(exchange);
            Map<String, String> params = Validation.parseRequestBody(rawBody);

            if (!FlowerValidation.requireAdmin(exchange, sessionService, params)) {
                return;
            }

            String name = params.get("name");
            String description = params.get("description");
            String imagePath = params.get("imagePath");
            String categoryRef = params.containsKey("categoryId") ? params.get("categoryId") : params.get("category");

            Double price = FlowerValidation.parseDoubleStrict(params.get("price"));
            if (price == null) {
                Validation.sendJson(exchange, 400, Validation.jsonMessage(false, "A valid numeric flower price (greater than 0) is required."));
                return;
            }

            int stockQuantity = 0;
            if (params.containsKey("stockQuantity") && Validation.isNotBlank(params.get("stockQuantity"))) {
                Integer parsedStock = FlowerValidation.parseIntStrict(params.get("stockQuantity"));
                if (parsedStock == null) {
                    Validation.sendJson(exchange, 400, Validation.jsonMessage(false, "Stock quantity must be a whole number."));
                    return;
                }
                stockQuantity = parsedStock;
            }

            Flower created = flowerService.addFlower(name, description, imagePath, categoryRef, price, stockQuantity);
            String responseJson = "{"
                + "\"success\":true,"
                + "\"message\":\"Flower added successfully.\","
                + "\"flower\":" + created.toJson()
                + "}";
            Validation.sendJson(exchange, 201, responseJson);
        } catch (IllegalArgumentException ex) {
            Validation.sendJson(exchange, 400, Validation.jsonMessage(false, ex.getMessage()));
        } catch (Exception ex) {
            Validation.sendJson(exchange, 500, Validation.jsonMessage(false, "Unexpected error while adding flower."));
        }
    }

    private void handleEditFlower(HttpExchange exchange, Map<String, String> queryParams) throws IOException {
        try {
            String rawBody = Validation.readRequestBody(exchange);
            Map<String, String> params = Validation.parseRequestBody(rawBody);

            if (!FlowerValidation.requireAdmin(exchange, sessionService, params)) {
                return;
            }

            String flowerId = FlowerValidation.resolveParam(queryParams, params, "flowerId", "id");
            if (flowerId == null) {
                Validation.sendJson(exchange, 400, Validation.jsonMessage(false, "flowerId is required to edit a flower."));
                return;
            }

            String newName = params.containsKey("name") ? params.get("name") : null;
            String newDescription = params.containsKey("description") ? params.get("description") : null;
            String newImagePath = params.containsKey("imagePath") ? params.get("imagePath") : null;
            String newCategory = params.containsKey("categoryId")
                ? params.get("categoryId")
                : (params.containsKey("category") ? params.get("category") : null);

            Flower updated = flowerService.editFlower(flowerId, newName, newDescription, newImagePath, newCategory);
            String responseJson = "{"
                + "\"success\":true,"
                + "\"message\":\"Flower details updated successfully.\","
                + "\"flower\":" + updated.toJson()
                + "}";
            Validation.sendJson(exchange, 200, responseJson);
        } catch (IllegalArgumentException ex) {
            Validation.sendJson(exchange, 400, Validation.jsonMessage(false, ex.getMessage()));
        } catch (Exception ex) {
            Validation.sendJson(exchange, 500, Validation.jsonMessage(false, "Unexpected error while updating flower."));
        }
    }

    private void handleDeleteFlower(HttpExchange exchange, Map<String, String> queryParams) throws IOException {
        try {
            String rawBody = Validation.readRequestBody(exchange);
            Map<String, String> params = Validation.parseRequestBody(rawBody);

            if (!FlowerValidation.requireAdmin(exchange, sessionService, params)) {
                return;
            }

            String flowerId = FlowerValidation.resolveParam(queryParams, params, "flowerId", "id");
            if (flowerId == null) {
                Validation.sendJson(exchange, 400, Validation.jsonMessage(false, "flowerId is required to delete a flower."));
                return;
            }

            Flower deleted = flowerService.deleteFlower(flowerId);
            String responseJson = "{"
                + "\"success\":true,"
                + "\"message\":\"Flower deleted successfully.\","
                + "\"deletedFlower\":" + deleted.toJson()
                + "}";
            Validation.sendJson(exchange, 200, responseJson);
        } catch (IllegalArgumentException ex) {
            Validation.sendJson(exchange, 400, Validation.jsonMessage(false, ex.getMessage()));
        } catch (Exception ex) {
            Validation.sendJson(exchange, 500, Validation.jsonMessage(false, "Unexpected error while deleting flower."));
        }
    }

    private void handleAssignCategory(HttpExchange exchange, Map<String, String> queryParams) throws IOException {
        try {
            String rawBody = Validation.readRequestBody(exchange);
            Map<String, String> params = Validation.parseRequestBody(rawBody);

            if (!FlowerValidation.requireAdmin(exchange, sessionService, params)) {
                return;
            }

            String flowerId = FlowerValidation.resolveParam(queryParams, params, "flowerId", "id");
            String categoryRef = FlowerValidation.resolveParam(queryParams, params, "categoryId", "category");
            if (flowerId == null || categoryRef == null) {
                Validation.sendJson(exchange, 400, Validation.jsonMessage(false, "Both flowerId and categoryId (or category) are required."));
                return;
            }

            Flower updated = flowerService.assignFlowerToCategory(flowerId, categoryRef);
            String responseJson = "{"
                + "\"success\":true,"
                + "\"message\":\"Flower assigned to category successfully.\","
                + "\"flower\":" + updated.toJson()
                + "}";
            Validation.sendJson(exchange, 200, responseJson);
        } catch (IllegalArgumentException ex) {
            Validation.sendJson(exchange, 400, Validation.jsonMessage(false, ex.getMessage()));
        } catch (Exception ex) {
            Validation.sendJson(exchange, 500, Validation.jsonMessage(false, "Unexpected error while assigning flower category."));
        }
    }
}
