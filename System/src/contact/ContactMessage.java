package contact;

import util.Validation;

/**
 * Model representing a contact inquiry submitted through the Flower Mart Contact Form.
 */
public class ContactMessage {

    private final String messageId;
    private final String name;
    private final String email;
    private final String subject;
    private final String message;
    private String status;
    private final String createdAt;

    public ContactMessage(
        String messageId,
        String name,
        String email,
        String subject,
        String message,
        String status,
        String createdAt
    ) {
        this.messageId = messageId;
        this.name = name;
        this.email = email;
        this.subject = subject;
        this.message = message;
        this.status = status;
        this.createdAt = createdAt;
    }

    public String getMessageId() { return messageId; }
    public String getName() { return name; }
    public String getEmail() { return email; }
    public String getSubject() { return subject; }
    public String getMessage() { return message; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getCreatedAt() { return createdAt; }

    public String toJson() {
        return "{"
            + "\"messageId\":\"" + Validation.escapeJson(messageId) + "\","
            + "\"name\":\"" + Validation.escapeJson(name) + "\","
            + "\"email\":\"" + Validation.escapeJson(email) + "\","
            + "\"subject\":\"" + Validation.escapeJson(subject) + "\","
            + "\"message\":\"" + Validation.escapeJson(message) + "\","
            + "\"status\":\"" + Validation.escapeJson(status) + "\","
            + "\"createdAt\":\"" + Validation.escapeJson(createdAt) + "\""
            + "}";
    }
}
