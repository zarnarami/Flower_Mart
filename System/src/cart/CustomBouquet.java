package cart;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import util.FlowerValidation;
import util.Validation;

/**
 * Model and authoritative pricing calculator for Custom Bouquets in Flower Mart.
 * Stores selected flowers/quantities alongside size, wrapping, ribbon, and card charges.
 */
public class CustomBouquet {

    public static class StemSelection {
        private final String flowerId;
        private final String flowerName;
        private final String color;
        private final int quantity;
        private final double unitPrice;

        public StemSelection(String flowerId, String flowerName, String color, int quantity, double unitPrice) {
            this.flowerId = flowerId;
            this.flowerName = flowerName;
            this.color = color == null ? "" : color;
            this.quantity = quantity;
            this.unitPrice = unitPrice;
        }

        public String getFlowerId() { return flowerId; }
        public String getFlowerName() { return flowerName; }
        public String getColor() { return color; }
        public int getQuantity() { return quantity; }
        public double getUnitPrice() { return unitPrice; }
        public double getLineTotal() { return unitPrice * quantity; }

        public String toJson() {
            return "{"
                + "\"flowerId\":\"" + Validation.escapeJson(flowerId) + "\","
                + "\"flowerName\":\"" + Validation.escapeJson(flowerName) + "\","
                + "\"color\":\"" + Validation.escapeJson(color) + "\","
                + "\"quantity\":" + quantity + ","
                + "\"unitPrice\":" + unitPrice + ","
                + "\"lineTotal\":" + getLineTotal()
                + "}";
        }
    }

    private static final Map<String, Double> SIZE_PRICES = createSizePrices();
    private static final Map<String, Double> WRAPPING_PRICES = createWrappingPrices();
    private static final Map<String, Double> RIBBON_PRICES = createRibbonPrices();
    private static final Map<String, Double> CARD_PRICES = createCardPrices();

    private static Map<String, Double> createSizePrices() {
        Map<String, Double> m = new LinkedHashMap<>();
        m.put("small", 40.0);
        m.put("medium", 80.0);
        m.put("large", 140.0);
        m.put("premium", 220.0);
        return Collections.unmodifiableMap(m);
    }

    private static Map<String, Double> createWrappingPrices() {
        Map<String, Double> m = new LinkedHashMap<>();
        m.put("classic-paper", 30.0);
        m.put("classic paper", 30.0);
        m.put("premium-wrapping", 75.0);
        m.put("premium wrapping", 75.0);
        m.put("kraft-paper", 25.0);
        m.put("kraft paper", 25.0);
        m.put("transparent-wrap", 40.0);
        m.put("transparent wrap", 40.0);
        m.put("designer-wrap", 110.0);
        m.put("designer wrap", 110.0);
        return Collections.unmodifiableMap(m);
    }

    private static Map<String, Double> createRibbonPrices() {
        Map<String, Double> m = new LinkedHashMap<>();
        m.put("blush-pink", 15.0);
        m.put("blush pink", 15.0);
        m.put("crimson-red", 15.0);
        m.put("crimson red", 15.0);
        m.put("champagne-gold", 25.0);
        m.put("champagne gold", 25.0);
        m.put("ivory-white", 15.0);
        m.put("ivory white", 15.0);
        m.put("sage-green", 20.0);
        m.put("sage green", 20.0);
        m.put("royal-plum", 20.0);
        m.put("royal plum", 20.0);
        return Collections.unmodifiableMap(m);
    }

    private static Map<String, Double> createCardPrices() {
        Map<String, Double> m = new LinkedHashMap<>();
        m.put("none", 0.0);
        m.put("no greeting card", 0.0);
        m.put("birthday", 25.0);
        m.put("birthday card", 25.0);
        m.put("anniversary", 25.0);
        m.put("anniversary card", 25.0);
        m.put("wedding", 30.0);
        m.put("wedding card", 30.0);
        m.put("congratulations", 25.0);
        m.put("congratulations card", 25.0);
        m.put("thank you", 25.0);
        m.put("thank you card", 25.0);
        m.put("custom message", 35.0);
        m.put("custom message card", 35.0);
        return Collections.unmodifiableMap(m);
    }

    public static Double resolveSizeCharge(String size) {
        return size == null ? null : SIZE_PRICES.get(size.trim().toLowerCase());
    }

    public static Double resolveWrappingCharge(String wrapping) {
        return wrapping == null ? null : WRAPPING_PRICES.get(wrapping.trim().toLowerCase());
    }

    public static Double resolveRibbonCharge(String ribbon) {
        return ribbon == null ? null : RIBBON_PRICES.get(ribbon.trim().toLowerCase());
    }

    public static Double resolveCardCharge(String card) {
        if (card == null || card.trim().isEmpty()) return 0.0;
        return CARD_PRICES.get(card.trim().toLowerCase());
    }

    private final String bouquetId;
    private final String title;
    private final List<StemSelection> stems;
    private final String sizeName;
    private final double sizeCharge;
    private final String wrappingName;
    private final double wrappingCharge;
    private final String ribbonName;
    private final double ribbonCharge;
    private final String greetingCardName;
    private final double cardCharge;
    private final String customMessage;
    private int quantity;

    public CustomBouquet(
        String bouquetId,
        String title,
        List<StemSelection> stems,
        String sizeName,
        double sizeCharge,
        String wrappingName,
        double wrappingCharge,
        String ribbonName,
        double ribbonCharge,
        String greetingCardName,
        double cardCharge,
        String customMessage,
        int quantity
    ) {
        this.bouquetId = bouquetId;
        this.title = title;
        this.stems = stems;
        this.sizeName = sizeName;
        this.sizeCharge = sizeCharge;
        this.wrappingName = wrappingName;
        this.wrappingCharge = wrappingCharge;
        this.ribbonName = ribbonName;
        this.ribbonCharge = ribbonCharge;
        this.greetingCardName = greetingCardName;
        this.cardCharge = cardCharge;
        this.customMessage = customMessage == null ? "" : customMessage;
        this.quantity = Math.max(1, quantity);
    }

    public String getBouquetId() { return bouquetId; }
    public String getTitle() { return title; }
    public List<StemSelection> getStems() { return stems; }
    public String getSizeName() { return sizeName; }
    public double getSizeCharge() { return sizeCharge; }
    public String getWrappingName() { return wrappingName; }
    public double getWrappingCharge() { return wrappingCharge; }
    public String getRibbonName() { return ribbonName; }
    public double getRibbonCharge() { return ribbonCharge; }
    public String getGreetingCardName() { return greetingCardName; }
    public double getCardCharge() { return cardCharge; }
    public String getCustomMessage() { return customMessage; }
    public int getQuantity() { return quantity; }
    public void setQuantity(int quantity) { this.quantity = Math.max(1, quantity); }

    public double getStemsTotal() {
        double sum = 0;
        for (StemSelection s : stems) {
            sum += s.getLineTotal();
        }
        return sum;
    }

    /** Total wrapping + ribbon + greeting card + arrangement size charges per bouquet. */
    public double getAddonChargesPerBouquet() {
        return sizeCharge + wrappingCharge + ribbonCharge + cardCharge;
    }

    public double getTotalAddonCharges() {
        return getAddonChargesPerBouquet() * quantity;
    }

    public double getUnitPrice() {
        return getStemsTotal() + getAddonChargesPerBouquet();
    }

    public double getTotalPrice() {
        return getUnitPrice() * quantity;
    }

    public String getStemsSummary() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < stems.size(); i++) {
            if (i > 0) sb.append(", ");
            StemSelection s = stems.get(i);
            sb.append(s.getQuantity() * quantity).append("x ").append(s.getFlowerName());
            if (!s.getColor().isEmpty()) {
                sb.append(" (").append(s.getColor()).append(")");
            }
        }
        return sb.toString();
    }

    public String toOrderSummaryText() {
        StringBuilder sb = new StringBuilder();
        sb.append(title).append(" x").append(quantity)
          .append(" [Stems: ").append(getStemsSummary())
          .append(" | Size: ").append(sizeName).append(" (").append(FlowerValidation.formatRupees(sizeCharge)).append(")")
          .append(" | Wrap: ").append(wrappingName).append(" (").append(FlowerValidation.formatRupees(wrappingCharge)).append(")")
          .append(" | Ribbon: ").append(ribbonName).append(" (").append(FlowerValidation.formatRupees(ribbonCharge)).append(")")
          .append(" | Card: ").append(greetingCardName).append(" (").append(FlowerValidation.formatRupees(cardCharge)).append(")");
        if (!customMessage.isEmpty()) {
            sb.append(" | Note: \"").append(customMessage).append("\"");
        }
        sb.append(" | Bouquet Total: ").append(FlowerValidation.formatRupees(getTotalPrice())).append("]");
        return sb.toString();
    }

    public String toJson() {
        StringBuilder stemsJson = new StringBuilder("[");
        for (int i = 0; i < stems.size(); i++) {
            if (i > 0) stemsJson.append(",");
            stemsJson.append(stems.get(i).toJson());
        }
        stemsJson.append("]");

        return "{"
            + "\"bouquetId\":\"" + Validation.escapeJson(bouquetId) + "\","
            + "\"title\":\"" + Validation.escapeJson(title) + "\","
            + "\"quantity\":" + quantity + ","
            + "\"stemsTotal\":" + getStemsTotal() + ","
            + "\"sizeName\":\"" + Validation.escapeJson(sizeName) + "\","
            + "\"sizeCharge\":" + sizeCharge + ","
            + "\"wrappingName\":\"" + Validation.escapeJson(wrappingName) + "\","
            + "\"wrappingCharge\":" + wrappingCharge + ","
            + "\"ribbonName\":\"" + Validation.escapeJson(ribbonName) + "\","
            + "\"ribbonCharge\":" + ribbonCharge + ","
            + "\"greetingCardName\":\"" + Validation.escapeJson(greetingCardName) + "\","
            + "\"cardCharge\":" + cardCharge + ","
            + "\"addonCharges\":" + getTotalAddonCharges() + ","
            + "\"customMessage\":\"" + Validation.escapeJson(customMessage) + "\","
            + "\"stemsSummary\":\"" + Validation.escapeJson(getStemsSummary()) + "\","
            + "\"unitPrice\":" + getUnitPrice() + ","
            + "\"totalPrice\":" + getTotalPrice() + ","
            + "\"formattedTotal\":\"" + Validation.escapeJson(FlowerValidation.formatRupees(getTotalPrice())) + "\","
            + "\"stems\":" + stemsJson
            + "}";
    }
}
