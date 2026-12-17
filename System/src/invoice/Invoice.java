package invoice;

import java.util.List;
import order.Order;
import order.OrderItem;
import util.FlowerValidation;
import util.Validation;

/**
 * Model representing an itemized tax/billing invoice for a Flower Mart order.
 */
public class Invoice {

    private final String invoiceNumber;
    private final String orderId;
    private final String customerName;
    private final String customerEmail;
    private final String deliveryAddress;
    private final List<OrderItem> items;
    private final double subtotal;
    private final double discountAmount;
    private final double bouquetAddonCharges;
    private final String bouquetDetails;
    private final String couponCode;
    private final double totalAmount;
    private final String paymentMethod;
    private final String paymentStatus;
    private final String issuedAt;

    public Invoice(Order order) {
        this.invoiceNumber = order.getInvoiceNumber();
        this.orderId = order.getOrderId();
        this.customerName = order.getCustomerName();
        this.customerEmail = order.getUserEmail();
        this.deliveryAddress = order.getDeliveryAddress();
        this.items = order.getItems();
        this.subtotal = order.getSubtotal();
        this.discountAmount = order.getDiscountAmount();
        this.bouquetAddonCharges = order.getBouquetAddonCharges();
        this.bouquetDetails = order.getBouquetDetails();
        this.couponCode = order.getCouponCode();
        this.totalAmount = order.getTotalAmount();
        this.paymentMethod = order.getPaymentMethod();
        this.paymentStatus = order.getPaymentStatus();
        this.issuedAt = order.getCreatedAt();
    }

    public String getInvoiceNumber() { return invoiceNumber; }
    public String getOrderId() { return orderId; }
    public String getCustomerName() { return customerName; }
    public String getCustomerEmail() { return customerEmail; }
    public String getDeliveryAddress() { return deliveryAddress; }
    public List<OrderItem> getItems() { return items; }
    public double getSubtotal() { return subtotal; }
    public double getDiscountAmount() { return discountAmount; }
    public double getBouquetAddonCharges() { return bouquetAddonCharges; }
    public String getBouquetDetails() { return bouquetDetails; }
    public String getCouponCode() { return couponCode; }
    public double getTotalAmount() { return totalAmount; }
    public String getPaymentMethod() { return paymentMethod; }
    public String getPaymentStatus() { return paymentStatus; }
    public String getIssuedAt() { return issuedAt; }

    public String toJson() {
        StringBuilder itemsJson = new StringBuilder("[");
        for (int i = 0; i < items.size(); i++) {
            if (i > 0) itemsJson.append(",");
            itemsJson.append(items.get(i).toJson());
        }
        itemsJson.append("]");

        return "{"
            + "\"invoiceNumber\":\"" + Validation.escapeJson(invoiceNumber) + "\","
            + "\"orderId\":\"" + Validation.escapeJson(orderId) + "\","
            + "\"seller\":\"Flower Mart - Vastral, Ahmedabad, Gujarat, India\","
            + "\"customerName\":\"" + Validation.escapeJson(customerName) + "\","
            + "\"customerEmail\":\"" + Validation.escapeJson(customerEmail) + "\","
            + "\"deliveryAddress\":\"" + Validation.escapeJson(deliveryAddress) + "\","
            + "\"couponCode\":\"" + Validation.escapeJson(couponCode) + "\","
            + "\"subtotal\":" + subtotal + ","
            + "\"formattedSubtotal\":\"" + Validation.escapeJson(FlowerValidation.formatRupees(subtotal)) + "\","
            + "\"discountAmount\":" + discountAmount + ","
            + "\"formattedDiscount\":\"" + Validation.escapeJson(FlowerValidation.formatRupees(discountAmount)) + "\","
            + "\"bouquetAddonCharges\":" + bouquetAddonCharges + ","
            + "\"formattedBouquetAddons\":\"" + Validation.escapeJson(FlowerValidation.formatRupees(bouquetAddonCharges)) + "\","
            + "\"bouquetDetails\":\"" + Validation.escapeJson(bouquetDetails) + "\","
            + "\"totalAmount\":" + totalAmount + ","
            + "\"formattedTotal\":\"" + Validation.escapeJson(FlowerValidation.formatRupees(totalAmount)) + "\","
            + "\"paymentMethod\":\"" + Validation.escapeJson(paymentMethod) + "\","
            + "\"paymentStatus\":\"" + Validation.escapeJson(paymentStatus) + "\","
            + "\"issuedAt\":\"" + Validation.escapeJson(issuedAt) + "\","
            + "\"items\":" + itemsJson
            + "}";
    }
}
