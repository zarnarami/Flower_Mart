package notification;

import database.DatabaseManager;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.atomic.AtomicInteger;
import javax.net.ssl.SSLSocketFactory;
import util.FlowerValidation;
import util.SystemValidation;

/**
 * Configurable email notification service for Flower Mart (Phase 4).
 * Reads private SMTP settings from System/config/email.properties or environment variables.
 * Supports SMTP socket delivery and preserves local notification logging fallback if SMTP is unavailable.
 */
public class EmailService {

    private static final DateTimeFormatter TS_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final DatabaseManager dbManager;
    private final List<EmailNotification> notifications = Collections.synchronizedList(new ArrayList<>());
    private final AtomicInteger counter = new AtomicInteger(1);

    private boolean emailEnabled = true;
    private String deliveryMode = "SMTP_OR_LOG";
    private String senderEmail = "noreply@flowermart.in";
    private String senderName = "Flower Mart India";
    private String smtpHost = "";
    private int smtpPort = 587;
    private boolean smtpSsl = false;
    private String smtpUsername = "";
    private String smtpPassword = "";

    public EmailService(DatabaseManager dbManager) {
        this.dbManager = dbManager;
        loadConfig();
    }

    /** Load previously dispatched email notifications from MySQL on startup. */
    public synchronized void hydrateFromDatabase() {
        if (dbManager == null || !dbManager.isDbAvailable()) {
            return;
        }
        List<Map<String, Object>> rows = dbManager.loadAllNotifications();
        if (rows.isEmpty()) return;
        notifications.clear();
        int maxId = 0;
        for (Map<String, Object> row : rows) {
            String id = (String) row.get("notificationId");
            notifications.add(new EmailNotification(
                id,
                (String) row.get("orderId"),
                (String) row.get("recipientEmail"),
                (String) row.get("eventType"),
                (String) row.get("subject"),
                (String) row.get("body"),
                (String) row.get("deliveryMode"),
                (String) row.get("status"),
                (String) row.get("sentAt")
            ));
            int dash = id.lastIndexOf('-');
            if (dash > 0) {
                try {
                    maxId = Math.max(maxId, Integer.parseInt(id.substring(dash + 1)));
                } catch (NumberFormatException ignored) {}
            }
        }
        if (maxId > 0) counter.set(maxId + 1);
    }

    private void loadConfig() {
        String[] candidates = new String[] {
            "System/config/email.properties",
            "../System/config/email.properties",
            "config/email.properties"
        };
        Properties props = new Properties();
        for (String path : candidates) {
            File file = new File(path);
            if (file.exists() && file.isFile()) {
                try (FileInputStream fis = new FileInputStream(file)) {
                    props.load(fis);
                } catch (Exception ignored) {
                    // Use defaults
                }
                break;
            }
        }

        this.emailEnabled = Boolean.parseBoolean(props.getProperty("email.enabled", "true"));
        this.deliveryMode = props.getProperty("email.mode", "LOG_AND_IN_MEMORY").trim();
        this.senderEmail = props.getProperty("email.sender", "noreply@flowermart.in").trim();
        this.senderName = props.getProperty("email.senderName", "Flower Mart India").trim();
        this.smtpHost = firstNonEmpty(System.getenv("FLOWERMART_SMTP_HOST"), props.getProperty("smtp.host"), "");
        try {
            String portStr = firstNonEmpty(System.getenv("FLOWERMART_SMTP_PORT"), props.getProperty("smtp.port"), "587");
            this.smtpPort = Integer.parseInt(portStr);
        } catch (NumberFormatException ignored) {
            this.smtpPort = 587;
        }
        this.smtpSsl = Boolean.parseBoolean(props.getProperty("smtp.ssl", "false"));
        this.smtpUsername = firstNonEmpty(System.getenv("FLOWERMART_SMTP_USER"), props.getProperty("smtp.username"), "");
        this.smtpPassword = firstNonEmpty(System.getenv("FLOWERMART_SMTP_PASSWORD"), props.getProperty("smtp.password"), "");
    }

    private String firstNonEmpty(String a, String b, String fallback) {
        if (a != null && !a.trim().isEmpty()) return a.trim();
        if (b != null && !b.trim().isEmpty()) return b.trim();
        return fallback;
    }

    public EmailNotification sendOrderConfirmation(
        String recipientEmail,
        String customerName,
        String orderId,
        String invoiceNumber,
        double totalAmount
    ) {
        String subject = "Flower Mart Order Confirmed - " + orderId;
        String body = "Dear " + customerName + ", your Flower Mart order " + orderId
            + " (Invoice: " + invoiceNumber + ") totaling "
            + FlowerValidation.formatRupees(totalAmount)
            + " has been placed successfully.";
        return dispatch(orderId, recipientEmail, "ORDER_CONFIRMATION", subject, body);
    }

    public EmailNotification sendOrderCancellation(
        String recipientEmail,
        String customerName,
        String orderId,
        double totalAmount
    ) {
        String subject = "Flower Mart Order Cancelled - " + orderId;
        String body = "Dear " + customerName + ", your order " + orderId
            + " (" + FlowerValidation.formatRupees(totalAmount)
            + ") has been cancelled and flower stock has been restored.";
        return dispatch(orderId, recipientEmail, "ORDER_CANCELLATION", subject, body);
    }

    public EmailNotification sendPaymentStatusNotification(
        String recipientEmail,
        String orderId,
        String paymentMethod,
        String paymentStatus,
        double amount
    ) {
        String subject = "Flower Mart Payment Update (" + paymentStatus + ") - " + orderId;
        String body = "Payment status for order " + orderId + " via " + paymentMethod
            + " (" + FlowerValidation.formatRupees(amount) + ") is now: " + paymentStatus + ".";
        return dispatch(orderId, recipientEmail, "PAYMENT_STATUS", subject, body);
    }

    public EmailNotification sendRegistrationConfirmation(String recipientEmail, String customerName) {
        String subject = "Welcome to Flower Mart - Registration Confirmed";
        String body = "Dear " + customerName + ", welcome to Flower Mart! Your customer account ("
            + recipientEmail + ") has been registered successfully.";
        return dispatch("", recipientEmail, "REGISTRATION_CONFIRMATION", subject, body);
    }

    public EmailNotification sendAdminOrderNotification(
        String orderId,
        String customerEmail,
        String eventAction,
        double totalAmount
    ) {
        String adminEmail = "admin@flowermart.in";
        String subject = "Flower Mart Admin Alert (" + eventAction + ") - " + orderId;
        String body = "Order " + orderId + " for customer " + customerEmail
            + " triggered event: " + eventAction + " (Amount: " + FlowerValidation.formatRupees(totalAmount) + ").";
        return dispatch(orderId, adminEmail, "ADMIN_ORDER_" + eventAction.toUpperCase(), subject, body);
    }

    private EmailNotification dispatch(
        String orderId,
        String recipientEmail,
        String eventType,
        String subject,
        String body
    ) {
        String id = String.format("NTF-%05d", counter.getAndIncrement());
        String timestamp = LocalDateTime.now().format(TS_FMT);
        String actualMode = deliveryMode;
        String status;

        if (!emailEnabled) {
            status = "DISABLED_SKIPPED";
        } else if (isSmtpConfigured() && ("SMTP".equalsIgnoreCase(deliveryMode) || "SMTP_OR_LOG".equalsIgnoreCase(deliveryMode))) {
            boolean sentViaSmtp = trySendViaSmtp(recipientEmail, subject, body);
            if (sentViaSmtp) {
                actualMode = "SMTP";
                status = "SENT_SMTP";
            } else {
                actualMode = "LOG_FALLBACK";
                status = "LOGGED_SMTP_UNAVAILABLE";
            }
        } else {
            actualMode = "LOG_AND_IN_MEMORY";
            status = "LOGGED_LOCAL";
        }

        EmailNotification note = new EmailNotification(
            id, orderId, recipientEmail, eventType, subject, body, actualMode, status, timestamp
        );

        notifications.add(note);
        writeToNotificationLog(note);
        if (dbManager != null) {
            dbManager.saveNotification(id, orderId, recipientEmail, eventType, subject, body, actualMode, status);
        }
        return note;
    }

    /** Return true only when private SMTP host + credentials/relay are configured. */
    public boolean isSmtpConfigured() {
        return smtpHost != null && !smtpHost.isEmpty() && !smtpUsername.isEmpty() && !smtpPassword.isEmpty();
    }

    /** Send plain-text email over standard Core Java SMTP socket without external dependencies. */
    private boolean trySendViaSmtp(String recipientEmail, String subject, String body) {
        Socket socket = null;
        try {
            if (smtpSsl) {
                SSLSocketFactory factory = (SSLSocketFactory) SSLSocketFactory.getDefault();
                socket = factory.createSocket();
                socket.connect(new InetSocketAddress(smtpHost, smtpPort), 3000);
            } else {
                socket = new Socket();
                socket.connect(new InetSocketAddress(smtpHost, smtpPort), 3000);
            }
            socket.setSoTimeout(4000);

            try (BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.US_ASCII));
                 PrintWriter out = new PrintWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8), true)) {

                if (!expectCode(in, "220")) return false;
                sendCmd(out, "EHLO flowermart.in");
                if (!expectCode(in, "250")) return false;

                if (!smtpUsername.isEmpty() && !smtpPassword.isEmpty()) {
                    sendCmd(out, "AUTH LOGIN");
                    if (!expectCode(in, "334")) return false;
                    sendCmd(out, Base64.getEncoder().encodeToString(smtpUsername.getBytes(StandardCharsets.UTF_8)));
                    if (!expectCode(in, "334")) return false;
                    sendCmd(out, Base64.getEncoder().encodeToString(smtpPassword.getBytes(StandardCharsets.UTF_8)));
                    if (!expectCode(in, "235")) return false;
                }

                sendCmd(out, "MAIL FROM:<" + senderEmail + ">");
                if (!expectCode(in, "250")) return false;

                sendCmd(out, "RCPT TO:<" + recipientEmail + ">");
                if (!expectCode(in, "250")) return false;

                sendCmd(out, "DATA");
                if (!expectCode(in, "354")) return false;

                out.print("From: " + senderName + " <" + senderEmail + ">\r\n");
                out.print("To: <" + recipientEmail + ">\r\n");
                out.print("Subject: " + subject + "\r\n");
                out.print("Content-Type: text/plain; charset=UTF-8\r\n\r\n");
                out.print(body.replace("\n.", "\n..") + "\r\n.\r\n");
                out.flush();
                if (!expectCode(in, "250")) return false;

                sendCmd(out, "QUIT");
                return true;
            }
        } catch (Exception ex) {
            SystemValidation.logSystemEvent("SMTP_FALLBACK", "SMTP unavailable (" + smtpHost + ":" + smtpPort + "), wrote to local log.");
            return false;
        } finally {
            if (socket != null) {
                try { socket.close(); } catch (IOException ignored) {}
            }
        }
    }

    private void sendCmd(PrintWriter out, String cmd) {
        out.print(cmd + "\r\n");
        out.flush();
    }

    private boolean expectCode(BufferedReader in, String expectedPrefix) throws IOException {
        String line;
        while ((line = in.readLine()) != null) {
            if (line.length() < 4 || line.charAt(3) == ' ') {
                return line.startsWith(expectedPrefix);
            }
        }
        return false;
    }

    private synchronized void writeToNotificationLog(EmailNotification note) {
        try {
            File logsDir = SystemValidation.locateLogsDir();
            if (logsDir != null) {
                File logFile = new File(logsDir, "notifications.log");
                try (PrintWriter out = new PrintWriter(new FileWriter(logFile, StandardCharsets.UTF_8, true))) {
                    out.printf(
                        "[%s] [%s] [%s] From=%s To=%s Order=%s Subject=\"%s\" Status=%s%n",
                        note.getSentAt(),
                        note.getEventType(),
                        note.getDeliveryMode(),
                        senderEmail,
                        note.getRecipientEmail(),
                        note.getOrderId(),
                        note.getSubject(),
                        note.getStatus()
                    );
                }
            }
        } catch (Exception ignored) {
            // Keep dispatch resilient
        }
    }

    public List<EmailNotification> getNotificationsForUser(String userEmail, String orderIdFilter) {
        List<EmailNotification> result = new ArrayList<>();
        synchronized (notifications) {
            for (EmailNotification note : notifications) {
                boolean matchesUser = userEmail == null || note.getRecipientEmail().equalsIgnoreCase(userEmail);
                boolean matchesOrder = orderIdFilter == null || orderIdFilter.trim().isEmpty()
                    || note.getOrderId().equalsIgnoreCase(orderIdFilter.trim());
                if (matchesUser && matchesOrder) {
                    result.add(note);
                }
            }
        }
        return result;
    }

    public boolean isEmailEnabled() { return emailEnabled; }
    public String getDeliveryMode() { return deliveryMode; }
    public String getSenderEmail() { return senderEmail; }
    public String getSmtpConfigSummary() { return smtpHost.isEmpty() ? "LOG_ONLY" : (smtpHost + ":" + smtpPort); }
}
