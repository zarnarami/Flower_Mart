package reports;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import java.io.IOException;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import service.CommerceService;
import service.SessionService;
import util.FlowerValidation;
import util.SystemValidation;
import util.Validation;

/**
 * HTTP handler for Sales Reports (Functionality 23).
 * Generates daily sales, monthly sales, total orders, revenue in INR, and best-selling flowers.
 * Restricted strictly to authenticated Admins.
 *
 * Endpoint:
 *   GET /api/reports/sales?type=daily|monthly|all&date=YYYY-MM-DD&month=YYYY-MM
 */
public class SalesReportGenerator implements HttpHandler {

    private final CommerceService commerceService;
    private final SessionService sessionService;

    public SalesReportGenerator(CommerceService commerceService, SessionService sessionService) {
        this.commerceService = commerceService;
        this.sessionService = sessionService;
    }

    @Override
    @SuppressWarnings("unchecked")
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

        try {
            Map<String, String> query = FlowerValidation.parseQueryParams(exchange.getRequestURI().getRawQuery());
            String type = query.getOrDefault("type", "all");

            LocalDate dateFilter = null;
            if (Validation.isNotBlank(query.get("date"))) {
                dateFilter = SystemValidation.parseDateStrict(query.get("date"));
                if (dateFilter == null) {
                    Validation.sendJson(exchange, 400, Validation.jsonMessage(false, "date must use YYYY-MM-DD format."));
                    return;
                }
            }

            YearMonth monthFilter = null;
            if (Validation.isNotBlank(query.get("month"))) {
                try {
                    monthFilter = YearMonth.parse(query.get("month").trim());
                } catch (Exception ex) {
                    Validation.sendJson(exchange, 400, Validation.jsonMessage(false, "month must use YYYY-MM format."));
                    return;
                }
            }

            Map<String, Object> report = commerceService.buildSalesReport(type, dateFilter, monthFilter);
            List<Map<String, Object>> bestSelling = (List<Map<String, Object>>) report.get("bestSellingFlowers");

            StringBuilder bestJson = new StringBuilder("[");
            for (int i = 0; i < bestSelling.size(); i++) {
                if (i > 0) bestJson.append(",");
                Map<String, Object> row = bestSelling.get(i);
                double rev = (Double) row.get("revenue");
                bestJson.append("{")
                    .append("\"flowerId\":\"").append(Validation.escapeJson((String) row.get("flowerId"))).append("\",")
                    .append("\"flowerName\":\"").append(Validation.escapeJson((String) row.get("flowerName"))).append("\",")
                    .append("\"unitsSold\":").append(row.get("unitsSold")).append(",")
                    .append("\"revenue\":").append(rev).append(",")
                    .append("\"formattedRevenue\":\"").append(Validation.escapeJson(FlowerValidation.formatRupees(rev))).append("\"")
                    .append("}");
            }
            bestJson.append("]");

            double totalRevenue = (Double) report.get("totalRevenue");
            String responseJson = "{"
                + "\"success\":true,"
                + "\"reportType\":\"" + Validation.escapeJson((String) report.get("reportType")) + "\","
                + "\"date\":\"" + Validation.escapeJson((String) report.get("date")) + "\","
                + "\"month\":\"" + Validation.escapeJson((String) report.get("month")) + "\","
                + "\"totalOrders\":" + report.get("totalOrders") + ","
                + "\"activeOrders\":" + report.get("activeOrders") + ","
                + "\"cancelledOrders\":" + report.get("cancelledOrders") + ","
                + "\"totalRevenue\":" + totalRevenue + ","
                + "\"formattedRevenue\":\"" + Validation.escapeJson(FlowerValidation.formatRupees(totalRevenue)) + "\","
                + "\"currency\":\"INR\","
                + "\"bestSellingFlowers\":" + bestJson
                + "}";
            Validation.sendJson(exchange, 200, responseJson);
        } catch (Exception ex) {
            Validation.sendJson(exchange, 500, Validation.jsonMessage(false, "Unexpected error while generating sales report."));
        }
    }
}
