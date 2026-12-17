package coupon;

import java.time.LocalDate;
import util.Validation;

/**
 * Model representing a discount coupon with expiry validation.
 */
public class Coupon {

    private final String couponId;
    private String code;
    private String discountType; // PERCENT or FLAT
    private double discountValue;
    private double minOrderAmount;
    private LocalDate expiryDate;
    private boolean active;

    public Coupon(
        String couponId,
        String code,
        String discountType,
        double discountValue,
        double minOrderAmount,
        LocalDate expiryDate,
        boolean active
    ) {
        this.couponId = couponId;
        this.code = code.toUpperCase();
        this.discountType = discountType.toUpperCase();
        this.discountValue = discountValue;
        this.minOrderAmount = minOrderAmount;
        this.expiryDate = expiryDate;
        this.active = active;
    }

    public String getCouponId() { return couponId; }
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code.toUpperCase(); }
    public String getDiscountType() { return discountType; }
    public void setDiscountType(String discountType) { this.discountType = discountType.toUpperCase(); }
    public double getDiscountValue() { return discountValue; }
    public void setDiscountValue(double discountValue) { this.discountValue = discountValue; }
    public double getMinOrderAmount() { return minOrderAmount; }
    public void setMinOrderAmount(double minOrderAmount) { this.minOrderAmount = minOrderAmount; }
    public LocalDate getExpiryDate() { return expiryDate; }
    public void setExpiryDate(LocalDate expiryDate) { this.expiryDate = expiryDate; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }

    public boolean isExpired() {
        return expiryDate != null && LocalDate.now().isAfter(expiryDate);
    }

    /** Compute INR discount amount for a given subtotal. */
    public double calculateDiscount(double subtotal) {
        if ("PERCENT".equalsIgnoreCase(discountType)) {
            return Math.round((subtotal * (discountValue / 100.0)) * 100.0) / 100.0;
        }
        return Math.min(subtotal, discountValue);
    }

    public String toJson() {
        return "{"
            + "\"couponId\":\"" + Validation.escapeJson(couponId) + "\","
            + "\"code\":\"" + Validation.escapeJson(code) + "\","
            + "\"discountType\":\"" + Validation.escapeJson(discountType) + "\","
            + "\"discountValue\":" + discountValue + ","
            + "\"minOrderAmount\":" + minOrderAmount + ","
            + "\"expiryDate\":\"" + Validation.escapeJson(expiryDate.toString()) + "\","
            + "\"active\":" + active + ","
            + "\"expired\":" + isExpired()
            + "}";
    }
}
