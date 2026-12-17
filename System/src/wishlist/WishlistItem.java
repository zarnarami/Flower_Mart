package wishlist;

import util.FlowerValidation;
import util.Validation;

/**
 * Model representing a saved flower in a customer's wishlist.
 */
public class WishlistItem {

    private final String flowerId;
    private final String flowerName;
    private final String categoryName;
    private final String imagePath;
    private final double price;
    private final String stockStatus;
    private final String addedAt;

    public WishlistItem(
        String flowerId,
        String flowerName,
        String categoryName,
        String imagePath,
        double price,
        String stockStatus,
        String addedAt
    ) {
        this.flowerId = flowerId;
        this.flowerName = flowerName;
        this.categoryName = categoryName;
        this.imagePath = imagePath;
        this.price = price;
        this.stockStatus = stockStatus;
        this.addedAt = addedAt;
    }

    public String getFlowerId() { return flowerId; }
    public String getFlowerName() { return flowerName; }
    public String getCategoryName() { return categoryName; }
    public String getImagePath() { return imagePath; }
    public double getPrice() { return price; }
    public String getStockStatus() { return stockStatus; }
    public String getAddedAt() { return addedAt; }

    public String toJson() {
        return "{"
            + "\"flowerId\":\"" + Validation.escapeJson(flowerId) + "\","
            + "\"flowerName\":\"" + Validation.escapeJson(flowerName) + "\","
            + "\"categoryName\":\"" + Validation.escapeJson(categoryName) + "\","
            + "\"imagePath\":\"" + Validation.escapeJson(imagePath) + "\","
            + "\"price\":" + price + ","
            + "\"formattedPrice\":\"" + Validation.escapeJson(FlowerValidation.formatRupees(price)) + "\","
            + "\"stockStatus\":\"" + Validation.escapeJson(stockStatus) + "\","
            + "\"addedAt\":\"" + Validation.escapeJson(addedAt) + "\""
            + "}";
    }
}
