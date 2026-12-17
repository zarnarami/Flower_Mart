package order;

import java.time.LocalDate;
import java.util.List;
import util.FlowerValidation;
import util.Validation;

/**
 * Model representing a customer flower order in Flower Mart.
 */
public class Order {

    private final String orderId;
    private final String userEmail;
    private final String customerName;
    private final String addressId;
    private final String deliveryAddress;
    private final List<OrderItem> items;
    private final double subtotal;
    private final double discountAmount;
    private final double bouquetAddonCharges;
    private final String couponCode;
    private final double totalAmount;
    private final String bouquetDetails;
    private final String invoiceNumber;
    private String status;
    private String paymentMethod;
    private String paymentStatus;
    private final LocalDate orderDate;
    private final String createdAt;
    private String updatedAt;

    public Order(
        String orderId,
        String userEmail,
        String customerName,
        String addressId,
        String deliveryAddress,
        List<OrderItem> items,
        double subtotal,
        double discountAmount,
        String couponCode,
        double totalAmount,
        String invoiceNumber,
        String status,
        String paymentMethod,
        String paymentStatus,
        LocalDate orderDate,
        String createdAt
    ) {
        this(
            orderId, userEmail, customerName, addressId, deliveryAddress, items,
            subtotal, discountAmount, 0.0, couponCode, totalAmount, "",
            invoiceNumber, status, paymentMethod, paymentStatus, orderDate, createdAt
        );
    }

    public Order(
        String orderId,
        String userEmail,
        String customerName,
        String addressId,
        String deliveryAddress,
        List<OrderItem> items,
        double subtotal,
        double discountAmount,
        double bouquetAddonCharges,
        String couponCode,
        double totalAmount,
        String bouquetDetails,
        String invoiceNumber,
        String status,
        String paymentMethod,
        String paymentStatus,
        LocalDate orderDate,
        String createdAt
    ) {
        this.orderId = orderId;
        this.userEmail = userEmail;
        this.customerName = customerName;
        this.addressId = addressId == null ? "" : addressId;
        this.deliveryAddress = deliveryAddress;
        this.items = items;
        this.subtotal = subtotal;
        this.discountAmount = discountAmount;
        this.bouquetAddonCharges = bouquetAddonCharges;
        this.couponCode = couponCode == null ? "" : couponCode;
        this.totalAmount = totalAmount;
        this.bouquetDetails = bouquetDetails == null ? "" : bouquetDetails;
        this.invoiceNumber = invoiceNumber;
        this.status = status;
        this.paymentMethod = paymentMethod;
        this.paymentStatus = paymentStatus;
        this.orderDate = orderDate;
        this.createdAt = createdAt;
        this.updatedAt = createdAt;
    }

    public String getOrderId() { return orderId; }
    public String getUserEmail() { return userEmail; }
    public String getCustomerName() { return customerName; }
    public String getAddressId() { return addressId; }
    public String getDeliveryAddress() { return deliveryAddress; }
    public List<OrderItem> getItems() { return items; }
    public double getSubtotal() { return subtotal; }
    public double getDiscountAmount() { return discountAmount; }
    public double getBouquetAddonCharges() { return bouquetAddonCharges; }
    public String getCouponCode() { return couponCode; }
    public double getTotalAmount() { return totalAmount; }
    public String getBouquetDetails() { return bouquetDetails; }
    public String getInvoiceNumber() { return invoiceNumber; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getPaymentMethod() { return paymentMethod; }
    public void setPaymentMethod(String paymentMethod) { this.paymentMethod = paymentMethod; }
    public String getPaymentStatus() { return paymentStatus; }
    public void setPaymentStatus(String paymentStatus) { this.paymentStatus = paymentStatus; }
    public LocalDate getOrderDate() { return orderDate; }
    public String getCreatedAt() { return createdAt; }
    public String getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(String updatedAt) { this.updatedAt = updatedAt; }

    public String toJson() {
        StringBuilder itemsJson = new StringBuilder("[");
        for (int i = 0; i < items.size(); i++) {
            if (i > 0) itemsJson.append(",");
            itemsJson.append(items.get(i).toJson());
        }
        itemsJson.append("]");

        return "{"
            + "\"orderId\":\"" + Validation.escapeJson(orderId) + "\","
            + "\"userEmail\":\"" + Validation.escapeJson(userEmail) + "\","
            + "\"customerName\":\"" + Validation.escapeJson(customerName) + "\","
            + "\"addressId\":\"" + Validation.escapeJson(addressId) + "\","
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
            + "\"invoiceNumber\":\"" + Validation.escapeJson(invoiceNumber) + "\","
            + "\"status\":\"" + Validation.escapeJson(status) + "\","
            + "\"paymentMethod\":\"" + Validation.escapeJson(paymentMethod) + "\","
            + "\"paymentStatus\":\"" + Validation.escapeJson(paymentStatus) + "\","
            + "\"orderDate\":\"" + Validation.escapeJson(orderDate.toString()) + "\","
            + "\"createdAt\":\"" + Validation.escapeJson(createdAt) + "\","
            + "\"updatedAt\":\"" + Validation.escapeJson(updatedAt) + "\","
            + "\"items\":" + itemsJson
            + "}";
    }
}
