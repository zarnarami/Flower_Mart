package payment;

import java.io.File;
import java.io.FileInputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.Base64;
import java.util.Properties;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * Core Java Razorpay Payment Gateway client (Phase 8).
 * Loads private API keys from System/config/payment.properties or environment variables.
 * Never exposes keySecret to frontend clients and never stores card/CVV numbers.
 */
public class RazorpayGateway {

    private static final Pattern RAZORPAY_ID_PATTERN = Pattern.compile("\"id\"\\s*:\\s*\"([^\"]+)\"");

    private final String keyId;
    private final String keySecret;
    private final String currency;
    private final HttpClient httpClient;

    public RazorpayGateway() {
        Properties props = loadProperties();
        this.keyId = firstNonEmpty(System.getenv("FLOWERMART_RAZORPAY_KEY_ID"), props.getProperty("razorpay.keyId"), "");
        this.keySecret = firstNonEmpty(System.getenv("FLOWERMART_RAZORPAY_KEY_SECRET"), props.getProperty("razorpay.keySecret"), "");
        this.currency = firstNonEmpty(System.getenv("FLOWERMART_PAYMENT_CURRENCY"), props.getProperty("payment.currency"), "INR");
        this.httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();
    }

    private Properties loadProperties() {
        Properties props = new Properties();
        for (String path : new String[] { "System/config/payment.properties", "../System/config/payment.properties", "config/payment.properties" }) {
            File file = new File(path);
            if (file.exists() && file.isFile()) {
                try (FileInputStream fis = new FileInputStream(file)) {
                    props.load(fis);
                } catch (Exception ignored) {}
                break;
            }
        }
        return props;
    }

    private String firstNonEmpty(String a, String b, String fallback) {
        if (a != null && !a.trim().isEmpty()) return a.trim();
        if (b != null && !b.trim().isEmpty()) return b.trim();
        return fallback;
    }

    /** True only when valid Razorpay API keyId and keySecret are configured. */
    public boolean isConfigured() {
        return !keyId.isEmpty() && !keySecret.isEmpty();
    }

    public String getPublicKeyId() {
        return isConfigured() ? keyId : "";
    }

    public String getCurrency() {
        return currency;
    }

    /**
     * Create an authoritative Razorpay Order on the backend via HTTPS API.
     * Throws IllegalStateException if credentials are unconfigured (never fakes success).
     */
    public String createRazorpayOrder(String localOrderId, double amountInRupees) throws Exception {
        if (!isConfigured()) {
            throw new IllegalStateException("Razorpay credentials are not configured in System/config/payment.properties.");
        }

        long amountPaise = Math.round(amountInRupees * 100.0);
        if (amountPaise <= 0) {
            throw new IllegalArgumentException("Payment amount must be greater than zero.");
        }

        String payload = "{\"amount\":" + amountPaise
            + ",\"currency\":\"" + currency + "\""
            + ",\"receipt\":\"" + localOrderId + "\"}";

        String basicAuth = Base64.getEncoder().encodeToString((keyId + ":" + keySecret).getBytes(StandardCharsets.UTF_8));
        HttpRequest req = HttpRequest.newBuilder()
            .uri(URI.create("https://api.razorpay.com/v1/orders"))
            .timeout(Duration.ofSeconds(15))
            .header("Authorization", "Basic " + basicAuth)
            .header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(payload, StandardCharsets.UTF_8))
            .build();

        HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        if (resp.statusCode() < 200 || resp.statusCode() >= 300) {
            throw new IllegalStateException("Razorpay order creation failed (HTTP " + resp.statusCode() + ").");
        }

        Matcher matcher = RAZORPAY_ID_PATTERN.matcher(resp.body());
        if (!matcher.find()) {
            throw new IllegalStateException("Invalid response from Razorpay Orders API.");
        }
        return matcher.group(1);
    }

    /**
     * Cryptographically verify Razorpay payment signature on the backend using HMAC-SHA256.
     */
    public boolean verifySignature(String razorpayOrderId, String razorpayPaymentId, String razorpaySignature) {
        if (!isConfigured()
            || razorpayOrderId == null || razorpayOrderId.trim().isEmpty()
            || razorpayPaymentId == null || razorpayPaymentId.trim().isEmpty()
            || razorpaySignature == null || razorpaySignature.trim().isEmpty()) {
            return false;
        }
        try {
            String message = razorpayOrderId.trim() + "|" + razorpayPaymentId.trim();
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(keySecret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] rawHmac = mac.doFinal(message.getBytes(StandardCharsets.UTF_8));
            String expectedHex = bytesToHex(rawHmac);
            return MessageDigest.isEqual(
                expectedHex.getBytes(StandardCharsets.UTF_8),
                razorpaySignature.trim().toLowerCase().getBytes(StandardCharsets.UTF_8)
            );
        } catch (Exception ex) {
            return false;
        }
    }

    private String bytesToHex(byte[] bytes) {
        StringBuilder sb = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) {
            sb.append(String.format("%02x", b & 0xff));
        }
        return sb.toString();
    }
}
