package review;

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
 * HTTP handler for Customer Feedback & Reviews (Functionality 19).
 *
 * Endpoints:
 *   GET    /api/reviews?flowerId=... - Display reviews & average star rating
 *   POST   /api/reviews              - Submit a star rating (1-5) and comment (Customer only)
 *   DELETE /api/reviews?reviewId=... - Delete a review (Owner customer or Admin)
 */
public class ReviewManager implements HttpHandler {

    private final CommerceService commerceService;
    private final SessionService sessionService;

    public ReviewManager(CommerceService commerceService, SessionService sessionService) {
        this.commerceService = commerceService;
        this.sessionService = sessionService;
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        if (FlowerValidation.handleCorsPreflight(exchange)) {
            return;
        }

        String method = exchange.getRequestMethod().toUpperCase();
        Map<String, String> query = FlowerValidation.parseQueryParams(exchange.getRequestURI().getRawQuery());

        switch (method) {
            case "GET":
                handleGetReviews(exchange, query);
                break;
            case "POST":
                handleAddReview(exchange);
                break;
            case "DELETE":
                handleDeleteReview(exchange, query);
                break;
            default:
                Validation.sendJson(exchange, 405, Validation.jsonMessage(false, "Method not allowed."));
                break;
        }
    }

    private void handleGetReviews(HttpExchange exchange, Map<String, String> query) throws IOException {
        String flowerId = FlowerValidation.resolveParam(query, null, "flowerId", "flower");
        List<FlowerReview> list = commerceService.getReviews(flowerId);

        int sumRating = 0;
        StringBuilder arr = new StringBuilder("[");
        for (int i = 0; i < list.size(); i++) {
            if (i > 0) arr.append(",");
            FlowerReview r = list.get(i);
            arr.append(r.toJson());
            sumRating += r.getRating();
        }
        arr.append("]");

        double avgRating = list.isEmpty() ? 0.0 : Math.round(((double) sumRating / list.size()) * 100.0) / 100.0;
        String responseJson = "{"
            + "\"success\":true,"
            + "\"count\":" + list.size() + ","
            + "\"averageRating\":" + avgRating + ","
            + "\"reviews\":" + arr
            + "}";
        Validation.sendJson(exchange, 200, responseJson);
    }

    private void handleAddReview(HttpExchange exchange) throws IOException {
        try {
            String rawBody = Validation.readRequestBody(exchange);
            Map<String, String> params = Validation.parseRequestBody(rawBody);
            String email = SystemValidation.requireCustomerEmail(exchange, sessionService, params);
            if (email == null) return;

            String flowerRef = FlowerValidation.resolveParam(null, params, "flowerId", "flower");
            Integer rating = FlowerValidation.parseIntStrict(params.get("rating"));
            String comment = params.get("comment");

            if (flowerRef == null || rating == null) {
                Validation.sendJson(exchange, 400, Validation.jsonMessage(false, "flowerId and numeric rating (1-5) are required."));
                return;
            }

            FlowerReview created = commerceService.addReview(email, flowerRef, rating, comment);
            Validation.sendJson(
                exchange,
                201,
                "{\"success\":true,\"message\":\"Review submitted successfully.\",\"review\":" + created.toJson() + "}"
            );
        } catch (IllegalArgumentException ex) {
            Validation.sendJson(exchange, 400, Validation.jsonMessage(false, ex.getMessage()));
        } catch (Exception ex) {
            Validation.sendJson(exchange, 500, Validation.jsonMessage(false, "Unexpected error while submitting review."));
        }
    }

    private void handleDeleteReview(HttpExchange exchange, Map<String, String> query) throws IOException {
        try {
            String rawBody = Validation.readRequestBody(exchange);
            Map<String, String> params = Validation.parseRequestBody(rawBody);
            String caller = SystemValidation.requireCustomerOrAdmin(exchange, sessionService, params);
            if (caller == null) return;

            String reviewId = FlowerValidation.resolveParam(query, params, "reviewId", "id");
            if (reviewId == null) {
                Validation.sendJson(exchange, 400, Validation.jsonMessage(false, "reviewId is required."));
                return;
            }

            commerceService.deleteReview(reviewId, caller);
            Validation.sendJson(exchange, 200, Validation.jsonMessage(true, "Review deleted successfully."));
        } catch (SecurityException ex) {
            Validation.sendJson(exchange, 403, Validation.jsonMessage(false, ex.getMessage()));
        } catch (IllegalArgumentException ex) {
            Validation.sendJson(exchange, 400, Validation.jsonMessage(false, ex.getMessage()));
        } catch (Exception ex) {
            Validation.sendJson(exchange, 500, Validation.jsonMessage(false, "Unexpected error while deleting review."));
        }
    }
}
