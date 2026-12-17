package payment;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import order.Order;
import service.CommerceService;
import service.SessionService;
import util.FlowerValidation;
import util.SystemValidation;
import util.Validation;

/**
 * HTTP handler for Payment Management & Razorpay Gateway Integration (Phase 8).
 * Supports Cash on Delivery (COD) and backend-verified Razorpay online payments.
 * Never stores sensitive card numbers or CVV, and never trusts frontend success without HMAC-SHA256 verification.
 *
 * Endpoints:
 *   GET  /api/payments                          - View own payments (or all for Admin) or ?orderId=...
 *   PUT  /api/payments                          - Admin updates payment status (PENDING, PAID, FAILED, REFUNDED)
 *   POST /api/payments                          - Payment method availability check
 *   GET  /api/payments/razorpay/config          - Check if Razorpay keys are configured (returns public keyId only)
 *   POST /api/payments/razorpay/create-order    - Create authoritative Razorpay order on backend
 *   POST /api/payments/razorpay/verify          - Verify Razorpay HMAC-SHA256 signature on backend
 *   POST /api/payments/razorpay/failed          - Record failed or cancelled payment safely
 */
public class PaymentManager implements HttpHandler {

    private final CommerceService commerceService;
    private final SessionService sessionService;
    private final RazorpayGateway razorpayGateway;

    public PaymentManager(CommerceService commerceService, SessionService sessionService) {
        this.commerceService = commerceService;
        this.sessionService = sessionService;
        this.razorpayGateway = new RazorpayGateway();
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        if (FlowerValidation.handleCorsPreflight(exchange)) {
            return;
        }

        String path = exchange.getRequestURI().getPath();
        String method = exchange.getRequestMethod().toUpperCase();
        Map<String, String> query = FlowerValidation.parseQueryParams(exchange.getRequestURI().getRawQuery());

        if (path.endsWith("/razorpay/config")) {
            if (!"GET".equals(method)) {
                Validation.sendJson(exchange, 405, Validation.jsonMessage(false, "Method not allowed. Use GET."));
                return;
            }
            handleRazorpayConfig(exchange);
            return;
        }

        if (path.endsWith("/razorpay/create-order")) {
            if (!"POST".equals(method)) {
                Validation.sendJson(exchange, 405, Validation.jsonMessage(false, "Method not allowed. Use POST."));
                return;
            }
            handleRazorpayCreateOrder(exchange);
            return;
        }

        if (path.endsWith("/razorpay/verify")) {
            if (!"POST".equals(method)) {
                Validation.sendJson(exchange, 405, Validation.jsonMessage(false, "Method not allowed. Use POST."));
                return;
            }
            handleRazorpayVerify(exchange);
            return;
        }

        if (path.endsWith("/razorpay/failed")) {
            if (!"POST".equals(method)) {
                Validation.sendJson(exchange, 405, Validation.jsonMessage(false, "Method not allowed. Use POST."));
                return;
            }
            handleRazorpayFailed(exchange);
            return;
        }

        if ("GET".equals(method)) {
            handleGetPayments(exchange, query);
        } else if ("PUT".equals(method)) {
            handleUpdatePaymentStatus(exchange, query);
        } else if ("POST".equals(method)) {
            handlePaymentMethodInfo(exchange);
        } else {
            Validation.sendJson(exchange, 405, Validation.jsonMessage(false, "Method not allowed."));
        }
    }

    private void handleRazorpayConfig(HttpExchange exchange) throws IOException {
        boolean configured = razorpayGateway.isConfigured();
        String msg = configured
            ? "Razorpay online payment gateway is active."
            : "Razorpay API credentials are not configured in System/config/payment.properties. Cash on Delivery (COD) is available.";
        String responseJson = "{"
            + "\"success\":true,"
            + "\"configured\":" + configured + ","
            + "\"keyId\":\"" + Validation.escapeJson(razorpayGateway.getPublicKeyId()) + "\","
            + "\"currency\":\"" + Validation.escapeJson(razorpayGateway.getCurrency()) + "\","
            + "\"message\":\"" + Validation.escapeJson(msg) + "\""
            + "}";
        Validation.sendJson(exchange, 200, responseJson);
    }

    private void handleRazorpayCreateOrder(HttpExchange exchange) throws IOException {
        try {
            String rawBody = Validation.readRequestBody(exchange);
            Map<String, String> params = Validation.parseRequestBody(rawBody);
            String caller = SystemValidation.requireCustomerOrAdmin(exchange, sessionService, params);
            if (caller == null) return;

            String orderId = params.get("orderId");
            if (!Validation.isNotBlank(orderId)) {
                Validation.sendJson(exchange, 400, Validation.jsonMessage(false, "orderId is required."));
                return;
            }
            Order order = commerceService.getOrderById(orderId);
            if (order == null) {
                Validation.sendJson(exchange, 404, Validation.jsonMessage(false, "Order not found."));
                return;
            }
            if (!"ADMIN".equals(caller) && !order.getUserEmail().equalsIgnoreCase(caller)) {
                Validation.sendJson(exchange, 403, Validation.jsonMessage(false, "Access denied for this order."));
                return;
            }
            if (!razorpayGateway.isConfigured()) {
                Validation.sendJson(
                    exchange,
                    503,
                    Validation.jsonMessage(false, "Razorpay credentials not configured. Please use Cash on Delivery (COD).")
                );
                return;
            }

            String razorpayOrderId = razorpayGateway.createRazorpayOrder(order.getOrderId(), order.getTotalAmount());
            String responseJson = "{"
                + "\"success\":true,"
                + "\"orderId\":\"" + Validation.escapeJson(order.getOrderId()) + "\","
                + "\"razorpayOrderId\":\"" + Validation.escapeJson(razorpayOrderId) + "\","
                + "\"keyId\":\"" + Validation.escapeJson(razorpayGateway.getPublicKeyId()) + "\","
                + "\"amountPaise\":" + Math.round(order.getTotalAmount() * 100.0) + ","
                + "\"currency\":\"" + Validation.escapeJson(razorpayGateway.getCurrency()) + "\""
                + "}";
            Validation.sendJson(exchange, 200, responseJson);
        } catch (IllegalStateException ex) {
            Validation.sendJson(exchange, 503, Validation.jsonMessage(false, ex.getMessage()));
        } catch (Exception ex) {
            Validation.sendJson(exchange, 500, Validation.jsonMessage(false, "Unable to initiate Razorpay payment order."));
        }
    }

    private void handleRazorpayVerify(HttpExchange exchange) throws IOException {
        try {
            String rawBody = Validation.readRequestBody(exchange);
            Map<String, String> params = Validation.parseRequestBody(rawBody);
            String caller = SystemValidation.requireCustomerOrAdmin(exchange, sessionService, params);
            if (caller == null) return;

            String orderId = params.get("orderId");
            String rzpOrderId = params.get("razorpayOrderId");
            String rzpPaymentId = params.get("razorpayPaymentId");
            String rzpSignature = params.get("razorpaySignature");

            if (!Validation.isNotBlank(orderId) || !Validation.isNotBlank(rzpOrderId)
                || !Validation.isNotBlank(rzpPaymentId) || !Validation.isNotBlank(rzpSignature)) {
                Validation.sendJson(exchange, 400, Validation.jsonMessage(false, "orderId, razorpayOrderId, razorpayPaymentId, and razorpaySignature are required."));
                return;
            }
            if (!razorpayGateway.isConfigured()) {
                Validation.sendJson(exchange, 503, Validation.jsonMessage(false, "Razorpay credentials not configured."));
                return;
            }
            if (!razorpayGateway.verifySignature(rzpOrderId, rzpPaymentId, rzpSignature)) {
                commerceService.recordFailedOnlinePayment(orderId, caller, "FAILED", "Invalid Razorpay payment signature rejected.");
                Validation.sendJson(exchange, 400, Validation.jsonMessage(false, "Payment signature verification failed. Order not confirmed."));
                return;
            }

            Payment verified = commerceService.completeVerifiedOnlinePayment(orderId, caller, rzpPaymentId);
            Validation.sendJson(
                exchange,
                200,
                "{\"success\":true,\"message\":\"Payment signature verified and order confirmed.\",\"payment\":" + verified.toJson() + "}"
            );
        } catch (SecurityException ex) {
            Validation.sendJson(exchange, 403, Validation.jsonMessage(false, ex.getMessage()));
        } catch (IllegalArgumentException ex) {
            Validation.sendJson(exchange, 400, Validation.jsonMessage(false, ex.getMessage()));
        } catch (Exception ex) {
            Validation.sendJson(exchange, 500, Validation.jsonMessage(false, "Unexpected error verifying payment signature."));
        }
    }

    private void handleRazorpayFailed(HttpExchange exchange) throws IOException {
        try {
            String rawBody = Validation.readRequestBody(exchange);
            Map<String, String> params = Validation.parseRequestBody(rawBody);
            String caller = SystemValidation.requireCustomerOrAdmin(exchange, sessionService, params);
            if (caller == null) return;

            String orderId = params.get("orderId");
            String status = params.getOrDefault("status", "FAILED");
            String reason = params.getOrDefault("reason", "Payment cancelled or failed by gateway.");
            if (!Validation.isNotBlank(orderId)) {
                Validation.sendJson(exchange, 400, Validation.jsonMessage(false, "orderId is required."));
                return;
            }

            Payment updated = commerceService.recordFailedOnlinePayment(orderId, caller, status, reason);
            Validation.sendJson(
                exchange,
                200,
                "{\"success\":true,\"message\":\"Payment failure status recorded.\",\"payment\":" + updated.toJson() + "}"
            );
        } catch (SecurityException ex) {
            Validation.sendJson(exchange, 403, Validation.jsonMessage(false, ex.getMessage()));
        } catch (IllegalArgumentException ex) {
            Validation.sendJson(exchange, 400, Validation.jsonMessage(false, ex.getMessage()));
        } catch (Exception ex) {
            Validation.sendJson(exchange, 500, Validation.jsonMessage(false, "Unexpected error recording payment status."));
        }
    }

    private void handleGetPayments(HttpExchange exchange, Map<String, String> query) throws IOException {
        String caller = SystemValidation.requireCustomerOrAdmin(exchange, sessionService, null);
        if (caller == null) return;

        String orderId = FlowerValidation.resolveParam(query, null, "orderId", "id");
        if (orderId != null) {
            Payment payment = commerceService.getPaymentByOrderId(orderId);
            if (payment == null) {
                Validation.sendJson(exchange, 404, Validation.jsonMessage(false, "Payment record not found."));
                return;
            }
            if (!"ADMIN".equals(caller) && !payment.getUserEmail().equalsIgnoreCase(caller)) {
                Validation.sendJson(exchange, 403, Validation.jsonMessage(false, "Access denied: cannot view another customer's payment."));
                return;
            }
            Validation.sendJson(exchange, 200, "{\"success\":true,\"payment\":" + payment.toJson() + "}");
            return;
        }

        List<Payment> payments = commerceService.getPaymentsForCaller(caller);
        StringBuilder itemsJson = new StringBuilder("[");
        for (int i = 0; i < payments.size(); i++) {
            if (i > 0) itemsJson.append(",");
            itemsJson.append(payments.get(i).toJson());
        }
        itemsJson.append("]");

        Validation.sendJson(
            exchange,
            200,
            "{\"success\":true,\"count\":" + payments.size() + ",\"payments\":" + itemsJson + "}"
        );
    }

    private void handleUpdatePaymentStatus(HttpExchange exchange, Map<String, String> query) throws IOException {
        try {
            String rawBody = Validation.readRequestBody(exchange);
            Map<String, String> params = Validation.parseRequestBody(rawBody);
            if (!SystemValidation.requireAdmin(exchange, sessionService, params)) return;

            String orderId = FlowerValidation.resolveParam(query, params, "orderId", "id");
            String status = params.get("paymentStatus");
            String note = params.get("note");
            if (orderId == null || !Validation.isNotBlank(status)) {
                Validation.sendJson(exchange, 400, Validation.jsonMessage(false, "orderId and paymentStatus are required."));
                return;
            }

            Payment updated = commerceService.updatePaymentStatus(orderId, status, note);
            Validation.sendJson(
                exchange,
                200,
                "{\"success\":true,\"message\":\"Payment status updated successfully.\",\"payment\":" + updated.toJson() + "}"
            );
        } catch (IllegalArgumentException ex) {
            Validation.sendJson(exchange, 400, Validation.jsonMessage(false, ex.getMessage()));
        } catch (Exception ex) {
            Validation.sendJson(exchange, 500, Validation.jsonMessage(false, "Unexpected error while updating payment."));
        }
    }

    private void handlePaymentMethodInfo(HttpExchange exchange) throws IOException {
        String rawBody = Validation.readRequestBody(exchange);
        Map<String, String> params = Validation.parseRequestBody(rawBody);
        String caller = SystemValidation.requireCustomerOrAdmin(exchange, sessionService, params);
        if (caller == null) return;

        String orderId = params.get("orderId");
        String method = params.getOrDefault("paymentMethod", "COD").trim().toUpperCase();
        if ("RAZORPAY".equals(method) || "ONLINE".equals(method) || "ONLINE_FUTURE".equals(method)) {
            boolean configured = razorpayGateway.isConfigured();
            Validation.sendJson(
                exchange,
                200,
                "{\"success\":true,\"supported\":" + configured + ",\"paymentMethod\":\"RAZORPAY\","
                + "\"message\":\"" + Validation.escapeJson(
                    configured
                        ? "Razorpay online payment is configured and ready."
                        : "Razorpay keys are not configured. Please use Cash on Delivery (COD)."
                ) + "\"}"
            );
            return;
        }
        if (!"COD".equals(method)) {
            Validation.sendJson(exchange, 400, Validation.jsonMessage(false, "Unsupported payment method. Supported: COD, RAZORPAY."));
            return;
        }

        if (Validation.isNotBlank(orderId)) {
            Payment payment = commerceService.getPaymentByOrderId(orderId);
            if (payment != null && ("ADMIN".equals(caller) || payment.getUserEmail().equalsIgnoreCase(caller))) {
                Validation.sendJson(exchange, 200, "{\"success\":true,\"paymentMethod\":\"COD\",\"payment\":" + payment.toJson() + "}");
                return;
            }
        }
        Validation.sendJson(
            exchange,
            200,
            "{\"success\":true,\"supported\":true,\"paymentMethod\":\"COD\",\"message\":\"Cash on Delivery is active for Flower Mart orders.\"}"
        );
    }
}
