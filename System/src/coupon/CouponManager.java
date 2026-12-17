package coupon;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import java.io.IOException;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import service.CommerceService;
import service.SessionService;
import util.FlowerValidation;
import util.SystemValidation;
import util.Validation;

/**
 * HTTP handler for Coupon & Discount Management (Functionality 17).
 *
 * Endpoints:
 *   GET    /api/coupons       - List active valid coupons (Admin sees all coupons)
 *   POST   /api/coupons       - Create a new discount coupon (Admin only)
 *   PUT    /api/coupons       - Update coupon status/expiry/discount (Admin only)
 *   DELETE /api/coupons       - Delete a coupon (Admin only)
 *   POST   /api/coupons/apply - Validate expiry & calculate discounted price in INR
 */
public class CouponManager implements HttpHandler {

    private final CommerceService commerceService;
    private final SessionService sessionService;

    public CouponManager(CommerceService commerceService, SessionService sessionService) {
        this.commerceService = commerceService;
        this.sessionService = sessionService;
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        if (FlowerValidation.handleCorsPreflight(exchange)) {
            return;
        }

        String path = exchange.getRequestURI().getPath();
        String method = exchange.getRequestMethod().toUpperCase();
        Map<String, String> query = FlowerValidation.parseQueryParams(exchange.getRequestURI().getRawQuery());

        if (path.endsWith("/apply")) {
            if (!"POST".equals(method)) {
                Validation.sendJson(exchange, 405, Validation.jsonMessage(false, "Method not allowed. Use POST."));
                return;
            }
            handleApplyCoupon(exchange);
            return;
        }

        switch (method) {
            case "GET":
                handleListCoupons(exchange);
                break;
            case "POST":
                handleCreateCoupon(exchange);
                break;
            case "PUT":
                handleUpdateCoupon(exchange, query);
                break;
            case "DELETE":
                handleDeleteCoupon(exchange, query);
                break;
            default:
                Validation.sendJson(exchange, 405, Validation.jsonMessage(false, "Method not allowed."));
                break;
        }
    }

    private void handleListCoupons(HttpExchange exchange) throws IOException {
        String token = Validation.extractToken(exchange, null);
        boolean isAdmin = sessionService.getLoggedInAdminEmail(token) != null;

        List<Coupon> coupons = commerceService.getAllCoupons(isAdmin);
        StringBuilder itemsJson = new StringBuilder("[");
        for (int i = 0; i < coupons.size(); i++) {
            if (i > 0) itemsJson.append(",");
            itemsJson.append(coupons.get(i).toJson());
        }
        itemsJson.append("]");

        Validation.sendJson(
            exchange,
            200,
            "{\"success\":true,\"count\":" + coupons.size() + ",\"coupons\":" + itemsJson + "}"
        );
    }

    private void handleCreateCoupon(HttpExchange exchange) throws IOException {
        try {
            String rawBody = Validation.readRequestBody(exchange);
            Map<String, String> params = Validation.parseRequestBody(rawBody);
            if (!SystemValidation.requireAdmin(exchange, sessionService, params)) return;

            String code = params.get("code");
            String discountType = params.getOrDefault("discountType", "PERCENT");
            Double discountValue = FlowerValidation.parseDoubleStrict(params.get("discountValue"));
            Double minOrder = params.containsKey("minOrderAmount")
                ? FlowerValidation.parseDoubleStrict(params.get("minOrderAmount"))
                : Double.valueOf(0.0);
            LocalDate expiry = SystemValidation.parseDateStrict(params.get("expiryDate"));

            if (discountValue == null || minOrder == null || expiry == null) {
                Validation.sendJson(
                    exchange,
                    400,
                    Validation.jsonMessage(false, "Provide valid code, discountValue, minOrderAmount, and expiryDate (YYYY-MM-DD).")
                );
                return;
            }

            Coupon created = commerceService.createCoupon(code, discountType, discountValue, minOrder, expiry);
            Validation.sendJson(
                exchange,
                201,
                "{\"success\":true,\"message\":\"Coupon created successfully.\",\"coupon\":" + created.toJson() + "}"
            );
        } catch (IllegalArgumentException ex) {
            Validation.sendJson(exchange, 400, Validation.jsonMessage(false, ex.getMessage()));
        } catch (Exception ex) {
            Validation.sendJson(exchange, 500, Validation.jsonMessage(false, "Unexpected error while creating coupon."));
        }
    }

    private void handleUpdateCoupon(HttpExchange exchange, Map<String, String> query) throws IOException {
        try {
            String rawBody = Validation.readRequestBody(exchange);
            Map<String, String> params = Validation.parseRequestBody(rawBody);
            if (!SystemValidation.requireAdmin(exchange, sessionService, params)) return;

            String code = FlowerValidation.resolveParam(query, params, "code");
            Boolean active = params.containsKey("active") ? Boolean.parseBoolean(params.get("active")) : null;
            LocalDate newExpiry = params.containsKey("expiryDate") ? SystemValidation.parseDateStrict(params.get("expiryDate")) : null;
            Double newValue = params.containsKey("discountValue") ? FlowerValidation.parseDoubleStrict(params.get("discountValue")) : null;

            if (params.containsKey("expiryDate") && newExpiry == null) {
                Validation.sendJson(exchange, 400, Validation.jsonMessage(false, "expiryDate must use YYYY-MM-DD format."));
                return;
            }

            Coupon updated = commerceService.updateCoupon(code, active, newExpiry, newValue);
            Validation.sendJson(
                exchange,
                200,
                "{\"success\":true,\"message\":\"Coupon updated successfully.\",\"coupon\":" + updated.toJson() + "}"
            );
        } catch (IllegalArgumentException ex) {
            Validation.sendJson(exchange, 400, Validation.jsonMessage(false, ex.getMessage()));
        } catch (Exception ex) {
            Validation.sendJson(exchange, 500, Validation.jsonMessage(false, "Unexpected error while updating coupon."));
        }
    }

    private void handleDeleteCoupon(HttpExchange exchange, Map<String, String> query) throws IOException {
        try {
            String rawBody = Validation.readRequestBody(exchange);
            Map<String, String> params = Validation.parseRequestBody(rawBody);
            if (!SystemValidation.requireAdmin(exchange, sessionService, params)) return;

            String code = FlowerValidation.resolveParam(query, params, "code");
            commerceService.deleteCoupon(code);
            Validation.sendJson(exchange, 200, Validation.jsonMessage(true, "Coupon deleted successfully."));
        } catch (IllegalArgumentException ex) {
            Validation.sendJson(exchange, 400, Validation.jsonMessage(false, ex.getMessage()));
        } catch (Exception ex) {
            Validation.sendJson(exchange, 500, Validation.jsonMessage(false, "Unexpected error while deleting coupon."));
        }
    }

    private void handleApplyCoupon(HttpExchange exchange) throws IOException {
        try {
            String rawBody = Validation.readRequestBody(exchange);
            Map<String, String> params = Validation.parseRequestBody(rawBody);

            String code = params.get("code");
            Double subtotal = FlowerValidation.parseDoubleStrict(params.get("subtotal"));
            if (subtotal == null) {
                String token = Validation.extractToken(exchange, params);
                String email = sessionService.getLoggedInUserEmail(token);
                if (email != null) {
                    subtotal = commerceService.calculateCartTotal(email);
                }
            }
            if (subtotal == null || subtotal <= 0) {
                Validation.sendJson(exchange, 400, Validation.jsonMessage(false, "Provide a valid subtotal > 0 (or add flowers to your cart)."));
                return;
            }

            Coupon coupon = commerceService.validateAndResolveCoupon(code, subtotal);
            double discount = coupon.calculateDiscount(subtotal);
            double finalAmount = Math.max(0.0, Math.round((subtotal - discount) * 100.0) / 100.0);

            String responseJson = "{"
                + "\"success\":true,"
                + "\"message\":\"Coupon applied successfully.\","
                + "\"code\":\"" + Validation.escapeJson(coupon.getCode()) + "\","
                + "\"subtotal\":" + subtotal + ","
                + "\"formattedSubtotal\":\"" + Validation.escapeJson(FlowerValidation.formatRupees(subtotal)) + "\","
                + "\"discountAmount\":" + discount + ","
                + "\"formattedDiscount\":\"" + Validation.escapeJson(FlowerValidation.formatRupees(discount)) + "\","
                + "\"finalTotal\":" + finalAmount + ","
                + "\"formattedFinalTotal\":\"" + Validation.escapeJson(FlowerValidation.formatRupees(finalAmount)) + "\""
                + "}";
            Validation.sendJson(exchange, 200, responseJson);
        } catch (IllegalArgumentException ex) {
            Validation.sendJson(exchange, 400, Validation.jsonMessage(false, ex.getMessage()));
        } catch (Exception ex) {
            Validation.sendJson(exchange, 500, Validation.jsonMessage(false, "Unexpected error while applying coupon."));
        }
    }
}
