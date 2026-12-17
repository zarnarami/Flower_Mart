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
 * HTTP handler for Flower Category Management (Functionality 6).
 *
 * Endpoints:
 *   GET      /api/categories        - Display all categories (or ?id=... with assigned flowers)
 *   POST     /api/categories        - Add a new category (Admin only)
 *   PUT      /api/categories        - Edit category name/description (Admin only)
 *   DELETE   /api/categories        - Delete a category (Admin only)
 *   POST|PUT /api/categories/assign - Assign a flower to a category (Admin only)
 */
public class CategoryManagement implements HttpHandler {

    private final FlowerService flowerService;
    private final SessionService sessionService;

    public CategoryManagement(FlowerService flowerService, SessionService sessionService) {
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

        if (path.endsWith("/assign")) {
            if (!"POST".equals(method) && !"PUT".equals(method)) {
                Validation.sendJson(exchange, 405, Validation.jsonMessage(false, "Method not allowed. Use POST or PUT."));
                return;
            }
            handleAssignFlower(exchange, queryParams);
            return;
        }

        if (!path.equals("/api/categories") && !path.equals("/api/categories/")) {
            Validation.sendJson(exchange, 404, Validation.jsonMessage(false, "Unknown category endpoint."));
            return;
        }

        switch (method) {
            case "GET":
                handleGetCategories(exchange, queryParams);
                break;
            case "POST":
                handleAddCategory(exchange);
                break;
            case "PUT":
                handleEditCategory(exchange, queryParams);
                break;
            case "DELETE":
                handleDeleteCategory(exchange, queryParams);
                break;
            default:
                Validation.sendJson(exchange, 405, Validation.jsonMessage(false, "Method not allowed."));
                break;
        }
    }

    private void handleGetCategories(HttpExchange exchange, Map<String, String> queryParams) throws IOException {
        String categoryId = FlowerValidation.resolveParam(queryParams, null, "categoryId", "id");
        if (categoryId != null) {
            FlowerCategory category = flowerService.findCategory(categoryId);
            if (category == null) {
                Validation.sendJson(exchange, 404, Validation.jsonMessage(false, "Category not found."));
                return;
            }
            List<Flower> assigned = flowerService.getAllFlowers(category.getCategoryId());
            StringBuilder flowersJson = new StringBuilder("[");
            for (int i = 0; i < assigned.size(); i++) {
                if (i > 0) flowersJson.append(",");
                flowersJson.append(assigned.get(i).toJson());
            }
            flowersJson.append("]");

            String responseJson = "{"
                + "\"success\":true,"
                + "\"category\":" + category.toJson(assigned.size()) + ","
                + "\"flowers\":" + flowersJson
                + "}";
            Validation.sendJson(exchange, 200, responseJson);
            return;
        }

        List<FlowerCategory> categories = flowerService.getAllCategories();
        StringBuilder itemsJson = new StringBuilder("[");
        for (int i = 0; i < categories.size(); i++) {
            if (i > 0) itemsJson.append(",");
            FlowerCategory cat = categories.get(i);
            itemsJson.append(cat.toJson(flowerService.countFlowersInCategory(cat.getCategoryId())));
        }
        itemsJson.append("]");

        String responseJson = "{"
            + "\"success\":true,"
            + "\"count\":" + categories.size() + ","
            + "\"categories\":" + itemsJson
            + "}";
        Validation.sendJson(exchange, 200, responseJson);
    }

    private void handleAddCategory(HttpExchange exchange) throws IOException {
        try {
            String rawBody = Validation.readRequestBody(exchange);
            Map<String, String> params = Validation.parseRequestBody(rawBody);

            if (!FlowerValidation.requireAdmin(exchange, sessionService, params)) {
                return;
            }

            String name = params.get("name");
            String description = params.get("description");
            FlowerCategory created = flowerService.addCategory(name, description);

            String responseJson = "{"
                + "\"success\":true,"
                + "\"message\":\"Category added successfully.\","
                + "\"category\":" + created.toJson(0)
                + "}";
            Validation.sendJson(exchange, 201, responseJson);
        } catch (IllegalArgumentException ex) {
            Validation.sendJson(exchange, 400, Validation.jsonMessage(false, ex.getMessage()));
        } catch (Exception ex) {
            Validation.sendJson(exchange, 500, Validation.jsonMessage(false, "Unexpected error while adding category."));
        }
    }

    private void handleEditCategory(HttpExchange exchange, Map<String, String> queryParams) throws IOException {
        try {
            String rawBody = Validation.readRequestBody(exchange);
            Map<String, String> params = Validation.parseRequestBody(rawBody);

            if (!FlowerValidation.requireAdmin(exchange, sessionService, params)) {
                return;
            }

            String categoryId = FlowerValidation.resolveParam(queryParams, params, "categoryId", "id");
            if (categoryId == null) {
                Validation.sendJson(exchange, 400, Validation.jsonMessage(false, "categoryId is required to edit a category."));
                return;
            }

            String newName = params.containsKey("name") ? params.get("name") : null;
            String newDescription = params.containsKey("description") ? params.get("description") : null;
            if (newName == null && newDescription == null) {
                Validation.sendJson(exchange, 400, Validation.jsonMessage(false, "Provide name or description to update."));
                return;
            }

            FlowerCategory updated = flowerService.editCategory(categoryId, newName, newDescription);
            int count = flowerService.countFlowersInCategory(updated.getCategoryId());

            String responseJson = "{"
                + "\"success\":true,"
                + "\"message\":\"Category updated successfully.\","
                + "\"category\":" + updated.toJson(count)
                + "}";
            Validation.sendJson(exchange, 200, responseJson);
        } catch (IllegalArgumentException ex) {
            Validation.sendJson(exchange, 400, Validation.jsonMessage(false, ex.getMessage()));
        } catch (Exception ex) {
            Validation.sendJson(exchange, 500, Validation.jsonMessage(false, "Unexpected error while updating category."));
        }
    }

    private void handleDeleteCategory(HttpExchange exchange, Map<String, String> queryParams) throws IOException {
        try {
            String rawBody = Validation.readRequestBody(exchange);
            Map<String, String> params = Validation.parseRequestBody(rawBody);

            if (!FlowerValidation.requireAdmin(exchange, sessionService, params)) {
                return;
            }

            String categoryId = FlowerValidation.resolveParam(queryParams, params, "categoryId", "id");
            if (categoryId == null) {
                Validation.sendJson(exchange, 400, Validation.jsonMessage(false, "categoryId is required to delete a category."));
                return;
            }

            int unassignedCount = flowerService.deleteCategory(categoryId);
            String responseJson = "{"
                + "\"success\":true,"
                + "\"message\":\"Category deleted successfully.\","
                + "\"unassignedFlowers\":" + unassignedCount
                + "}";
            Validation.sendJson(exchange, 200, responseJson);
        } catch (IllegalArgumentException ex) {
            Validation.sendJson(exchange, 400, Validation.jsonMessage(false, ex.getMessage()));
        } catch (Exception ex) {
            Validation.sendJson(exchange, 500, Validation.jsonMessage(false, "Unexpected error while deleting category."));
        }
    }

    private void handleAssignFlower(HttpExchange exchange, Map<String, String> queryParams) throws IOException {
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
            Validation.sendJson(exchange, 500, Validation.jsonMessage(false, "Unexpected error while assigning flower to category."));
        }
    }
}
