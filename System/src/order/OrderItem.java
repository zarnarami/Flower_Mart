package order;

import util.FlowerValidation;
import util.Validation;

/**
 * Model representing an individual flower item within a placed order.
 */
public class OrderItem {

    private final String flowerId;
    private final String flowerName;
    private final int quantity;
    private final double unitPrice;
    private final double lineTotal;

    public OrderItem(String flowerId, String flowerName, int quantity, double unitPrice) {
        this.flowerId = flowerId;
        this.flowerName = flowerName;
        this.quantity = quantity;
        this.unitPrice = unitPrice;
        this.lineTotal = unitPrice * quantity;
    }

    public String getFlowerId() { return flowerId; }
    public String getFlowerName() { return flowerName; }
    public int getQuantity() { return quantity; }
    public double getUnitPrice() { return unitPrice; }
    public double getLineTotal() { return lineTotal; }

    public String toJson() {
        return "{"
            + "\"flowerId\":\"" + Validation.escapeJson(flowerId) + "\","
            + "\"flowerName\":\"" + Validation.escapeJson(flowerName) + "\","
            + "\"quantity\":" + quantity + ","
            + "\"unitPrice\":" + unitPrice + ","
            + "\"formattedUnitPrice\":\"" + Validation.escapeJson(FlowerValidation.formatRupees(unitPrice)) + "\","
            + "\"lineTotal\":" + lineTotal + ","
            + "\"formattedLineTotal\":\"" + Validation.escapeJson(FlowerValidation.formatRupees(lineTotal)) + "\""
            + "}";
    }
}
