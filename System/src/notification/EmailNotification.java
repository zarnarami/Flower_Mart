package notification;

import util.Validation;

/**
 * Model representing an email notification record in Flower Mart
 * (order confirmation, order cancellation, and payment status updates).
 */
public class EmailNotification {

    private final String notificationId;
    private final String orderId;
    private final String recipientEmail;
    private final String eventType;
    private final String subject;
    private final String body;
    private final String deliveryMode;
    private final String status;
    private final String sentAt;

    public EmailNotification(
        String notificationId,
        String orderId,
        String recipientEmail,
        String eventType,
        String subject,
        String body,
        String deliveryMode,
        String status,
        String sentAt
    ) {
        this.notificationId = notificationId;
        this.orderId = orderId == null ? "" : orderId;
        this.recipientEmail = recipientEmail;
        this.eventType = eventType;
        this.subject = subject;
        this.body = body;
        this.deliveryMode = deliveryMode;
        this.status = status;
        this.sentAt = sentAt;
    }

    public String getNotificationId() { return notificationId; }
    public String getOrderId() { return orderId; }
    public String getRecipientEmail() { return recipientEmail; }
    public String getEventType() { return eventType; }
    public String getSubject() { return subject; }
    public String getBody() { return body; }
    public String getDeliveryMode() { return deliveryMode; }
    public String getStatus() { return status; }
    public String getSentAt() { return sentAt; }

    public String toJson() {
        return "{"
            + "\"notificationId\":\"" + Validation.escapeJson(notificationId) + "\","
            + "\"orderId\":\"" + Validation.escapeJson(orderId) + "\","
            + "\"recipientEmail\":\"" + Validation.escapeJson(recipientEmail) + "\","
            + "\"eventType\":\"" + Validation.escapeJson(eventType) + "\","
            + "\"subject\":\"" + Validation.escapeJson(subject) + "\","
            + "\"body\":\"" + Validation.escapeJson(body) + "\","
            + "\"deliveryMode\":\"" + Validation.escapeJson(deliveryMode) + "\","
            + "\"status\":\"" + Validation.escapeJson(status) + "\","
            + "\"sentAt\":\"" + Validation.escapeJson(sentAt) + "\""
            + "}";
    }
}
