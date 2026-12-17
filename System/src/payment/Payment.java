package payment;

import util.FlowerValidation;
import util.Validation;

/**
 * Model representing payment details for an order.
 * Supports Cash on Delivery (COD) and preserves online payment integration as future scope.
 * Never stores sensitive card, CVV, PIN, or banking credentials.
 */
public class Payment {

    private final String paymentId;
    private final String orderId;
    private final String userEmail;
    private String paymentMethod; // COD or ONLINE_FUTURE
    private final double amount;
    private String paymentStatus; // PENDING, PAID, FAILED, CANCELLED, REFUNDED
    private final String transactionRef;
    private String paymentNote;
    private String updatedAt;

    public Payment(
        String paymentId,
        String orderId,
        String userEmail,
        String paymentMethod,
        double amount,
        String paymentStatus,
        String transactionRef,
        String paymentNote,
        String updatedAt
    ) {
        this.paymentId = paymentId;
        this.orderId = orderId;
        this.userEmail = userEmail;
        this.paymentMethod = paymentMethod;
        this.amount = amount;
        this.paymentStatus = paymentStatus;
        this.transactionRef = transactionRef;
        this.paymentNote = paymentNote == null ? "" : paymentNote;
        this.updatedAt = updatedAt;
    }

    public String getPaymentId() { return paymentId; }
    public String getOrderId() { return orderId; }
    public String getUserEmail() { return userEmail; }
    public String getPaymentMethod() { return paymentMethod; }
    public void setPaymentMethod(String paymentMethod) { this.paymentMethod = paymentMethod; }
    public double getAmount() { return amount; }
    public String getPaymentStatus() { return paymentStatus; }
    public void setPaymentStatus(String paymentStatus) { this.paymentStatus = paymentStatus; }
    public String getTransactionRef() { return transactionRef; }
    public String getPaymentNote() { return paymentNote; }
    public void setPaymentNote(String paymentNote) { this.paymentNote = paymentNote; }
    public String getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(String updatedAt) { this.updatedAt = updatedAt; }

    public String toJson() {
        return "{"
            + "\"paymentId\":\"" + Validation.escapeJson(paymentId) + "\","
            + "\"orderId\":\"" + Validation.escapeJson(orderId) + "\","
            + "\"userEmail\":\"" + Validation.escapeJson(userEmail) + "\","
            + "\"paymentMethod\":\"" + Validation.escapeJson(paymentMethod) + "\","
            + "\"amount\":" + amount + ","
            + "\"formattedAmount\":\"" + Validation.escapeJson(FlowerValidation.formatRupees(amount)) + "\","
            + "\"paymentStatus\":\"" + Validation.escapeJson(paymentStatus) + "\","
            + "\"transactionRef\":\"" + Validation.escapeJson(transactionRef) + "\","
            + "\"paymentNote\":\"" + Validation.escapeJson(paymentNote) + "\","
            + "\"updatedAt\":\"" + Validation.escapeJson(updatedAt) + "\""
            + "}";
    }
}
