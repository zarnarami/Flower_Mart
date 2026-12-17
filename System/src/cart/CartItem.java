package cart;

import util.FlowerValidation;
import util.Validation;

/**
 * Model representing a line item in a customer's Shopping Cart.
 */
public class CartItem {

    private final String flowerId;
    private String flowerName;
    private String imagePath;
    private double unitPrice;
    private int quantity;

    public CartItem(String flowerId, String flowerName, String imagePath, double unitPrice, int quantity) {
        this.flowerId = flowerId;
        this.flowerName = flowerName;
        this.imagePath = imagePath;
        this.unitPrice = unitPrice;
        this.quantity = quantity;
    }

    public String getFlowerId() { return flowerId; }
    public String getFlowerName() { return flowerName; }
    public void setFlowerName(String flowerName) { this.flowerName = flowerName; }
    public String getImagePath() { return imagePath; }
    public void setImagePath(String imagePath) { this.imagePath = imagePath; }
    public double getUnitPrice() { return unitPrice; }
    public void setUnitPrice(double unitPrice) { this.unitPrice = unitPrice; }
    public int getQuantity() { return quantity; }
    public void setQuantity(int quantity) { this.quantity = quantity; }

    public double getLineTotal() {
        return unitPrice * quantity;
    }

    public String toJson() {
        return "{"
            + "\"flowerId\":\"" + Validation.escapeJson(flowerId) + "\","
            + "\"flowerName\":\"" + Validation.escapeJson(flowerName) + "\","
            + "\"imagePath\":\"" + Validation.escapeJson(imagePath) + "\","
            + "\"unitPrice\":" + unitPrice + ","
            + "\"formattedUnitPrice\":\"" + Validation.escapeJson(FlowerValidation.formatRupees(unitPrice)) + "\","
            + "\"quantity\":" + quantity + ","
            + "\"lineTotal\":" + getLineTotal() + ","
            + "\"formattedLineTotal\":\"" + Validation.escapeJson(FlowerValidation.formatRupees(getLineTotal())) + "\""
            + "}";
    }
}
