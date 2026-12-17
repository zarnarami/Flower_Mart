package flower;

import util.FlowerValidation;
import util.Validation;

/**
 * Represents an individual flower product in Flower Mart,
 * including its category, individual INR price, and available stock.
 */
public class Flower {

    private String flowerId;
    private String name;
    private String description;
    private String imagePath;
    private String categoryId;
    private String categoryName;
    private double price;
    private int stockQuantity;

    public Flower(
        String flowerId,
        String name,
        String description,
        String imagePath,
        String categoryId,
        String categoryName,
        double price,
        int stockQuantity
    ) {
        this.flowerId = flowerId;
        this.name = name;
        this.description = description;
        this.imagePath = imagePath;
        this.categoryId = categoryId == null ? "" : categoryId;
        this.categoryName = categoryName == null || categoryName.isEmpty() ? "Uncategorized" : categoryName;
        this.price = price;
        this.stockQuantity = Math.max(0, stockQuantity);
    }

    public String getFlowerId() {
        return flowerId;
    }

    public void setFlowerId(String flowerId) {
        this.flowerId = flowerId;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getImagePath() {
        return imagePath;
    }

    public void setImagePath(String imagePath) {
        this.imagePath = imagePath;
    }

    public String getCategoryId() {
        return categoryId;
    }

    public void setCategoryId(String categoryId) {
        this.categoryId = categoryId == null ? "" : categoryId;
    }

    public String getCategoryName() {
        return categoryName;
    }

    public void setCategoryName(String categoryName) {
        this.categoryName = categoryName == null || categoryName.isEmpty() ? "Uncategorized" : categoryName;
    }

    public double getPrice() {
        return price;
    }

    public void setPrice(double price) {
        this.price = price;
    }

    public String getFormattedPrice() {
        return FlowerValidation.formatRupees(price);
    }

    public int getStockQuantity() {
        return stockQuantity;
    }

    public void setStockQuantity(int stockQuantity) {
        this.stockQuantity = Math.max(0, stockQuantity);
    }

    /** Returns "Out of Stock" when quantity is zero, otherwise "In Stock". */
    public String getStockStatus() {
        return stockQuantity <= 0 ? "Out of Stock" : "In Stock";
    }

    /** Convert flower details into a JSON object string. */
    public String toJson() {
        return "{"
            + "\"flowerId\":\"" + Validation.escapeJson(flowerId) + "\","
            + "\"name\":\"" + Validation.escapeJson(name) + "\","
            + "\"description\":\"" + Validation.escapeJson(description) + "\","
            + "\"imagePath\":\"" + Validation.escapeJson(imagePath) + "\","
            + "\"categoryId\":\"" + Validation.escapeJson(categoryId) + "\","
            + "\"categoryName\":\"" + Validation.escapeJson(categoryName) + "\","
            + "\"price\":" + price + ","
            + "\"formattedPrice\":\"" + Validation.escapeJson(getFormattedPrice()) + "\","
            + "\"currency\":\"INR\","
            + "\"stockQuantity\":" + stockQuantity + ","
            + "\"stockStatus\":\"" + Validation.escapeJson(getStockStatus()) + "\""
            + "}";
    }
}
