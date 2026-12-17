package review;

import util.Validation;

/**
 * Model representing customer feedback and star rating for a flower.
 */
public class FlowerReview {

    private final String reviewId;
    private final String flowerId;
    private final String flowerName;
    private final String userEmail;
    private final String customerName;
    private final int rating;
    private final String comment;
    private final String createdAt;

    public FlowerReview(
        String reviewId,
        String flowerId,
        String flowerName,
        String userEmail,
        String customerName,
        int rating,
        String comment,
        String createdAt
    ) {
        this.reviewId = reviewId;
        this.flowerId = flowerId;
        this.flowerName = flowerName;
        this.userEmail = userEmail;
        this.customerName = customerName;
        this.rating = rating;
        this.comment = comment;
        this.createdAt = createdAt;
    }

    public String getReviewId() { return reviewId; }
    public String getFlowerId() { return flowerId; }
    public String getFlowerName() { return flowerName; }
    public String getUserEmail() { return userEmail; }
    public String getCustomerName() { return customerName; }
    public int getRating() { return rating; }
    public String getComment() { return comment; }
    public String getCreatedAt() { return createdAt; }

    public String toJson() {
        return "{"
            + "\"reviewId\":\"" + Validation.escapeJson(reviewId) + "\","
            + "\"flowerId\":\"" + Validation.escapeJson(flowerId) + "\","
            + "\"flowerName\":\"" + Validation.escapeJson(flowerName) + "\","
            + "\"customerName\":\"" + Validation.escapeJson(customerName) + "\","
            + "\"rating\":" + rating + ","
            + "\"comment\":\"" + Validation.escapeJson(comment) + "\","
            + "\"createdAt\":\"" + Validation.escapeJson(createdAt) + "\""
            + "}";
    }
}
