package dashboard;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import database.DatabaseManager;
import flower.Flower;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import order.Order;
import service.CommerceService;
import service.SessionService;
import user.User;
import util.FlowerValidation;
import util.SystemValidation;
import util.Validation;

/**
 * HTTP handler for Admin Dashboard Management (Functionality 24) and Admin Customer List.
 * Aggregates total flowers, categories, customers, orders, sales revenue,
 * low-stock products, recent orders, and live MySQL/JDBC status.
 *
 * Endpoints:
 *   GET /api/admin/dashboard?lowStockThreshold=15
 *   GET /api/admin/customers
 */
public class AdminDashboard implements HttpHandler {

    private final CommerceService commerceService;
    private final SessionService sessionService;
    private final DatabaseManager dbManager;

    public AdminDashboard(
        CommerceService commerceService,
        SessionService sessionService,
        DatabaseManager dbManager
    ) {
        this.commerceService = commerceService;
        this.sessionService = sessionService;
        this.dbManager = dbManager;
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
        if (!SystemValidation.requireAdmin(exchange, sessionService, null)) {
            return;
        }

        String path = exchange.getRequestURI().getPath();
        if (path.endsWith("/customers")) {
            handleListCustomers(exchange);
            return;
        }

        Map<String, String> query = FlowerValidation.parseQueryParams(exchange.getRequestURI().getRawQuery());
        Integer threshold = Validation.isNotBlank(query.get("lowStockThreshold"))
            ? FlowerValidation.parseIntStrict(query.get("lowStockThreshold"))
            : Integer.valueOf(15);
        if (threshold == null || threshold < 0) {
            Validation.sendJson(exchange, 400, Validation.jsonMessage(false, "lowStockThreshold must be a non-negative integer."));
            return;
        }

        int totalFlowers = commerceService.getAllFlowers().size();
        int totalCategories = commerceService.getAllCategories().size();
        int totalCustomers = commerceService.getTotalCustomersCount();
        int totalOrders = commerceService.getTotalOrdersCount();
        double totalSales = commerceService.calculateTotalSales();

        List<Flower> lowStock = commerceService.getLowStockFlowers(threshold);
        StringBuilder lowJson = new StringBuilder("[");
        for (int i = 0; i < lowStock.size(); i++) {
            if (i > 0) lowJson.append(",");
            lowJson.append(lowStock.get(i).toJson());
        }
        lowJson.append("]");

        List<Order> recentOrders = commerceService.getRecentOrders(5);
        StringBuilder recentJson = new StringBuilder("[");
        for (int i = 0; i < recentOrders.size(); i++) {
            if (i > 0) recentJson.append(",");
            recentJson.append(recentOrders.get(i).toJson());
        }
        recentJson.append("]");

        boolean dbConnected = dbManager != null && dbManager.isDbAvailable();
        int tablesCount = dbManager != null ? dbManager.listDatabaseTables().size() : 0;

        String responseJson = "{"
            + "\"success\":true,"
            + "\"dashboard\":{"
            + "\"totalFlowers\":" + totalFlowers + ","
            + "\"totalCategories\":" + totalCategories + ","
            + "\"totalCustomers\":" + totalCustomers + ","
            + "\"totalOrders\":" + totalOrders + ","
            + "\"totalSales\":" + totalSales + ","
            + "\"formattedTotalSales\":\"" + Validation.escapeJson(FlowerValidation.formatRupees(totalSales)) + "\","
            + "\"lowStockThreshold\":" + threshold + ","
            + "\"lowStockCount\":" + lowStock.size() + ","
            + "\"lowStockProducts\":" + lowJson + ","
            + "\"recentOrders\":" + recentJson + ","
            + "\"database\":{"
            + "\"connected\":" + dbConnected + ","
            + "\"databaseName\":\"flower_mart_db\","
            + "\"tablesCount\":" + tablesCount
            + "}"
            + "}"
            + "}";
        Validation.sendJson(exchange, 200, responseJson);
    }

    private void handleListCustomers(HttpExchange exchange) throws IOException {
        List<User> customers = commerceService.getRegisteredCustomers();
        StringBuilder arr = new StringBuilder("[");
        for (int i = 0; i < customers.size(); i++) {
            if (i > 0) arr.append(",");
            arr.append(customers.get(i).toJson());
        }
        arr.append("]");

        String responseJson = "{"
            + "\"success\":true,"
            + "\"count\":" + customers.size() + ","
            + "\"customers\":" + arr
            + "}";
        Validation.sendJson(exchange, 200, responseJson);
    }
}
