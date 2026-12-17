package address;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import service.CommerceService;
import service.SessionService;
import util.FlowerValidation;
import util.SystemValidation;
import util.Validation;

/**
 * HTTP handler for Customer Address Management (Functionality 18).
 *
 * Endpoints:
 *   GET      /api/addresses         - List customer's saved addresses
 *   POST     /api/addresses         - Add a new customer address
 *   PUT      /api/addresses         - Edit an existing address
 *   DELETE   /api/addresses         - Delete an address (?addressId=...)
 *   POST|PUT /api/addresses/default - Set default delivery address
 */
public class AddressManager implements HttpHandler {

    private final CommerceService commerceService;
    private final SessionService sessionService;

    public AddressManager(CommerceService commerceService, SessionService sessionService) {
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

        if (path.endsWith("/default")) {
            if (!"POST".equals(method) && !"PUT".equals(method)) {
                Validation.sendJson(exchange, 405, Validation.jsonMessage(false, "Method not allowed. Use POST or PUT."));
                return;
            }
            handleSetDefault(exchange, query);
            return;
        }

        switch (method) {
            case "GET":
                handleListAddresses(exchange);
                break;
            case "POST":
                handleAddAddress(exchange);
                break;
            case "PUT":
                handleEditAddress(exchange, query);
                break;
            case "DELETE":
                handleDeleteAddress(exchange, query);
                break;
            default:
                Validation.sendJson(exchange, 405, Validation.jsonMessage(false, "Method not allowed."));
                break;
        }
    }

    private void handleListAddresses(HttpExchange exchange) throws IOException {
        String email = SystemValidation.requireCustomerEmail(exchange, sessionService, null);
        if (email == null) return;
        Validation.sendJson(exchange, 200, buildAddressListJson(email, null));
    }

    private void handleAddAddress(HttpExchange exchange) throws IOException {
        try {
            String rawBody = Validation.readRequestBody(exchange);
            Map<String, String> params = Validation.parseRequestBody(rawBody);
            String email = SystemValidation.requireCustomerEmail(exchange, sessionService, params);
            if (email == null) return;

            boolean isDefault = "true".equalsIgnoreCase(params.get("isDefault"));
            CustomerAddress created = commerceService.addAddress(
                email,
                params.get("fullName"),
                params.get("phone"),
                params.get("streetAddress"),
                params.get("landmark"),
                params.get("city"),
                params.get("state"),
                params.get("pincode"),
                params.get("addressType"),
                isDefault
            );

            Validation.sendJson(
                exchange,
                201,
                "{\"success\":true,\"message\":\"Address added successfully.\",\"address\":" + created.toJson() + "}"
            );
        } catch (IllegalArgumentException ex) {
            Validation.sendJson(exchange, 400, Validation.jsonMessage(false, ex.getMessage()));
        } catch (Exception ex) {
            Validation.sendJson(exchange, 500, Validation.jsonMessage(false, "Unexpected error while adding address."));
        }
    }

    private void handleEditAddress(HttpExchange exchange, Map<String, String> query) throws IOException {
        try {
            String rawBody = Validation.readRequestBody(exchange);
            Map<String, String> params = Validation.parseRequestBody(rawBody);
            String email = SystemValidation.requireCustomerEmail(exchange, sessionService, params);
            if (email == null) return;

            String addressId = FlowerValidation.resolveParam(query, params, "addressId", "id");
            if (addressId == null) {
                Validation.sendJson(exchange, 400, Validation.jsonMessage(false, "addressId is required."));
                return;
            }

            Boolean makeDefault = params.containsKey("isDefault") ? Boolean.parseBoolean(params.get("isDefault")) : null;
            CustomerAddress updated = commerceService.editAddress(
                email,
                addressId,
                params.containsKey("fullName") ? params.get("fullName") : null,
                params.containsKey("phone") ? params.get("phone") : null,
                params.containsKey("streetAddress") ? params.get("streetAddress") : null,
                params.containsKey("landmark") ? params.get("landmark") : null,
                params.containsKey("city") ? params.get("city") : null,
                params.containsKey("state") ? params.get("state") : null,
                params.containsKey("pincode") ? params.get("pincode") : null,
                params.containsKey("addressType") ? params.get("addressType") : null,
                makeDefault
            );

            Validation.sendJson(
                exchange,
                200,
                "{\"success\":true,\"message\":\"Address updated successfully.\",\"address\":" + updated.toJson() + "}"
            );
        } catch (IllegalArgumentException ex) {
            Validation.sendJson(exchange, 400, Validation.jsonMessage(false, ex.getMessage()));
        } catch (Exception ex) {
            Validation.sendJson(exchange, 500, Validation.jsonMessage(false, "Unexpected error while editing address."));
        }
    }

    private void handleSetDefault(HttpExchange exchange, Map<String, String> query) throws IOException {
        try {
            String rawBody = Validation.readRequestBody(exchange);
            Map<String, String> params = Validation.parseRequestBody(rawBody);
            String email = SystemValidation.requireCustomerEmail(exchange, sessionService, params);
            if (email == null) return;

            String addressId = FlowerValidation.resolveParam(query, params, "addressId", "id");
            if (addressId == null) {
                Validation.sendJson(exchange, 400, Validation.jsonMessage(false, "addressId is required."));
                return;
            }

            CustomerAddress updated = commerceService.setDefaultAddress(email, addressId);
            Validation.sendJson(
                exchange,
                200,
                "{\"success\":true,\"message\":\"Default address updated successfully.\",\"address\":" + updated.toJson() + "}"
            );
        } catch (IllegalArgumentException ex) {
            Validation.sendJson(exchange, 400, Validation.jsonMessage(false, ex.getMessage()));
        } catch (Exception ex) {
            Validation.sendJson(exchange, 500, Validation.jsonMessage(false, "Unexpected error while setting default address."));
        }
    }

    private void handleDeleteAddress(HttpExchange exchange, Map<String, String> query) throws IOException {
        try {
            String rawBody = Validation.readRequestBody(exchange);
            Map<String, String> params = Validation.parseRequestBody(rawBody);
            String email = SystemValidation.requireCustomerEmail(exchange, sessionService, params);
            if (email == null) return;

            String addressId = FlowerValidation.resolveParam(query, params, "addressId", "id");
            if (addressId == null) {
                Validation.sendJson(exchange, 400, Validation.jsonMessage(false, "addressId is required."));
                return;
            }

            commerceService.deleteAddress(email, addressId);
            Validation.sendJson(exchange, 200, buildAddressListJson(email, "Address deleted successfully."));
        } catch (IllegalArgumentException ex) {
            Validation.sendJson(exchange, 400, Validation.jsonMessage(false, ex.getMessage()));
        } catch (Exception ex) {
            Validation.sendJson(exchange, 500, Validation.jsonMessage(false, "Unexpected error while deleting address."));
        }
    }

    private String buildAddressListJson(String email, String message) {
        List<CustomerAddress> addresses = commerceService.getAddresses(email);
        StringBuilder arr = new StringBuilder("[");
        for (int i = 0; i < addresses.size(); i++) {
            if (i > 0) arr.append(",");
            arr.append(addresses.get(i).toJson());
        }
        arr.append("]");

        StringBuilder sb = new StringBuilder("{");
        sb.append("\"success\":true,");
        if (message != null) {
            sb.append("\"message\":\"").append(Validation.escapeJson(message)).append("\",");
        }
        sb.append("\"count\":").append(addresses.size()).append(",");
        sb.append("\"addresses\":").append(arr);
        sb.append("}");
        return sb.toString();
    }
}
