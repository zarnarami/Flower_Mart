package service;

import address.CustomerAddress;
import cart.CartItem;
import cart.CustomBouquet;
import contact.ContactMessage;
import coupon.Coupon;
import database.DatabaseManager;
import flower.Flower;
import flower.FlowerCategory;
import invoice.Invoice;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import notification.EmailService;
import order.Order;
import order.OrderItem;
import payment.Payment;
import review.FlowerReview;
import user.User;
import util.FlowerValidation;
import util.SystemValidation;
import util.Validation;
import wishlist.WishlistItem;

/**
 * Core business service coordinating Functionalities 9 to 24 and integrating
 * with existing UserService, FlowerService, EmailService, and JDBC DatabaseManager.
 */
public class CommerceService {

    private static final DateTimeFormatter TS_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final DateTimeFormatter ID_DATE_FMT = DateTimeFormatter.ofPattern("yyyyMMdd");

    private final UserService userService;
    private final FlowerService flowerService;
    private final DatabaseManager dbManager;
    private final EmailService emailService;

    // Customer-scoped collections keyed by normalized user email
    private final Map<String, Map<String, CartItem>> cartsByUser = Collections.synchronizedMap(new LinkedHashMap<>());
    private final Map<String, Map<String, CustomBouquet>> customBouquetsByUser = Collections.synchronizedMap(new LinkedHashMap<>());
    private final Map<String, Map<String, WishlistItem>> wishlistsByUser = Collections.synchronizedMap(new LinkedHashMap<>());
    private final Map<String, Map<String, CustomerAddress>> addressesByUser = Collections.synchronizedMap(new LinkedHashMap<>());

    // System-wide collections
    private final Map<String, Coupon> couponsByCode = Collections.synchronizedMap(new LinkedHashMap<>());
    private final Map<String, Order> ordersById = Collections.synchronizedMap(new LinkedHashMap<>());
    private final Map<String, Order> ordersByInvoice = Collections.synchronizedMap(new LinkedHashMap<>());
    private final Map<String, Payment> paymentsByOrderId = Collections.synchronizedMap(new LinkedHashMap<>());
    private final List<FlowerReview> reviews = Collections.synchronizedList(new ArrayList<>());
    private final Map<String, ContactMessage> contactMessages = Collections.synchronizedMap(new LinkedHashMap<>());

    private final AtomicInteger bouquetCounter = new AtomicInteger(1);
    private final AtomicInteger addressCounter = new AtomicInteger(1);
    private final AtomicInteger couponCounter = new AtomicInteger(1);
    private final AtomicInteger orderCounter = new AtomicInteger(1);
    private final AtomicInteger paymentCounter = new AtomicInteger(1);
    private final AtomicInteger reviewCounter = new AtomicInteger(1);
    private final AtomicInteger contactCounter = new AtomicInteger(1);

    public CommerceService(
        UserService userService,
        FlowerService flowerService,
        DatabaseManager dbManager,
        EmailService emailService
    ) {
        this.userService = userService;
        this.flowerService = flowerService;
        this.dbManager = dbManager;
        this.emailService = emailService;
        seedInitialCoupons();
    }

    private void seedInitialCoupons() {
        LocalDate nextYear = LocalDate.now().plusYears(1);
        Coupon c1 = new Coupon("CPN-001", "BLOOM10", "PERCENT", 10.0, 100.0, nextYear, true);
        Coupon c2 = new Coupon("CPN-002", "WELCOME50", "FLAT", 50.0, 250.0, nextYear, true);
        couponsByCode.put(c1.getCode(), c1);
        couponsByCode.put(c2.getCode(), c2);
        couponCounter.set(3);
    }

    /** Ensure an in-memory User record is synced into MySQL when DB connectivity is active. */
    private void syncUserToDb(String userEmail) {
        if (dbManager == null || !dbManager.isDbAvailable()) return;
        User user = userService.getUserByEmail(userEmail);
        if (user != null) {
            dbManager.upsertUser(user.getName(), user.getEmail(), user.getPhone(), user.getPasswordHash());
        }
    }

    /** Load persisted coupons, addresses, cart, wishlist, orders, payments, reviews, and contact messages from MySQL. */
    public synchronized void hydrateFromDatabase() {
        if (dbManager == null || !dbManager.isDbAvailable()) {
            return;
        }

        List<Map<String, Object>> couponRows = dbManager.loadAllCoupons();
        if (!couponRows.isEmpty()) {
            couponsByCode.clear();
            int maxCpn = 0;
            for (Map<String, Object> c : couponRows) {
                String cid = (String) c.get("couponId");
                String code = ((String) c.get("code")).toUpperCase();
                couponsByCode.put(code, new Coupon(
                    cid, code, (String) c.get("discountType"),
                    (Double) c.get("discountValue"), (Double) c.get("minOrderAmount"),
                    (LocalDate) c.get("expiryDate"), (Boolean) c.get("active")
                ));
                maxCpn = Math.max(maxCpn, extractSeq(cid));
            }
            if (maxCpn > 0) couponCounter.set(maxCpn + 1);
        }

        int maxAdr = 0;
        for (Map<String, Object> a : dbManager.loadAllAddresses()) {
            String adrId = (String) a.get("addressId");
            String email = ((String) a.get("userEmail")).toLowerCase();
            getOrCreateAddresses(email).put(adrId, new CustomerAddress(
                adrId, email, (String) a.get("fullName"), (String) a.get("phone"),
                (String) a.get("streetAddress"), (String) a.get("landmark"),
                (String) a.get("city"), (String) a.get("state"), (String) a.get("pincode"),
                (String) a.get("addressType"), (Boolean) a.get("isDefault")
            ));
            maxAdr = Math.max(maxAdr, extractSeq(adrId));
        }
        if (maxAdr > 0) addressCounter.set(maxAdr + 1);

        for (Map<String, Object> ci : dbManager.loadAllCartItems()) {
            String email = ((String) ci.get("userEmail")).toLowerCase();
            String fid = (String) ci.get("flowerId");
            String bqId = (String) ci.get("bouquetId");
            int qty = (Integer) ci.get("quantity");
            String bqData = (String) ci.get("customBouquetData");

            if (bqId != null && !bqId.isEmpty() && bqData != null && !bqData.isEmpty()) {
                try {
                    Map<String, String> parsed = Validation.parseRequestBody(bqData);
                    addCustomBouquetRecordFromParams(
                        email, bqId, parsed.get("stems"), parsed.get("size"),
                        parsed.get("wrapping"), parsed.get("ribbon"),
                        parsed.get("card"), parsed.get("message"), qty
                    );
                    bouquetCounter.set(Math.max(bouquetCounter.get(), extractSeq(bqId) + 1));
                } catch (Exception ignored) {}
            } else {
                Flower f = flowerService.findFlower(fid);
                if (f != null) {
                    getOrCreateCart(email).put(fid, new CartItem(fid, f.getName(), f.getImagePath(), f.getPrice(), qty));
                }
            }
        }

        for (Map<String, Object> wi : dbManager.loadAllWishlistItems()) {
            String email = ((String) wi.get("userEmail")).toLowerCase();
            String fid = (String) wi.get("flowerId");
            Flower f = flowerService.findFlower(fid);
            if (f != null) {
                getOrCreateWishlist(email).put(fid, new WishlistItem(
                    fid, f.getName(), f.getCategoryName(), f.getImagePath(),
                    f.getPrice(), f.getStockStatus(), (String) wi.get("addedAt")
                ));
            }
        }

        int maxOrd = 0;
        int maxPay = 0;
        for (Map<String, Object> o : dbManager.loadAllOrders()) {
            String oid = (String) o.get("orderId");
            String email = ((String) o.get("userEmail")).toLowerCase();
            List<OrderItem> oItems = new ArrayList<>();
            for (Map<String, Object> ir : dbManager.loadOrderItems(oid)) {
                oItems.add(new OrderItem(
                    (String) ir.get("flowerId"),
                    (String) ir.get("flowerName"),
                    (Integer) ir.get("quantity"),
                    (Double) ir.get("unitPrice")
                ));
            }
            String invNum = (String) o.get("invoiceNumber");
            String payMethod = o.get("paymentMethod") == null ? "COD" : (String) o.get("paymentMethod");
            String payStatus = o.get("paymentStatus") == null ? "PENDING" : (String) o.get("paymentStatus");
            Order order = new Order(
                oid, email, (String) o.get("customerName"),
                (String) o.get("addressId"), (String) o.get("deliveryAddress"),
                oItems, (Double) o.get("subtotal"), (Double) o.get("discountAmount"),
                o.get("bouquetAddonCharges") == null ? 0.0 : (Double) o.get("bouquetAddonCharges"),
                (String) o.get("couponCode"), (Double) o.get("totalAmount"),
                (String) o.get("bouquetDetails"),
                invNum, (String) o.get("orderStatus"), payMethod, payStatus,
                (LocalDate) o.get("orderDate"), (String) o.get("createdAt")
            );
            ordersById.put(oid, order);
            ordersByInvoice.put(invNum, order);
            maxOrd = Math.max(maxOrd, extractSeq(oid));

            String payId = (String) o.get("paymentId");
            if (payId != null) {
                paymentsByOrderId.put(oid, new Payment(
                    payId, oid, email, payMethod, (Double) o.get("totalAmount"),
                    payStatus, (String) o.get("transactionRef"),
                    (String) o.get("paymentNote"), (String) o.get("paymentUpdated")
                ));
                maxPay = Math.max(maxPay, extractSeq(payId));
            }
        }
        if (maxOrd > 0) orderCounter.set(maxOrd + 1);
        if (maxPay > 0) paymentCounter.set(maxPay + 1);

        int maxRev = 0;
        for (Map<String, Object> r : dbManager.loadAllReviews()) {
            String rid = (String) r.get("reviewId");
            reviews.add(new FlowerReview(
                rid, (String) r.get("flowerId"), (String) r.get("flowerName"),
                (String) r.get("userEmail"), (String) r.get("customerName"),
                (Integer) r.get("rating"), (String) r.get("comment"), (String) r.get("createdAt")
            ));
            maxRev = Math.max(maxRev, extractSeq(rid));
        }
        if (maxRev > 0) reviewCounter.set(maxRev + 1);

        int maxMsg = 0;
        for (Map<String, Object> m : dbManager.loadAllContactMessages()) {
            String mid = (String) m.get("messageId");
            contactMessages.put(mid, new ContactMessage(
                mid, (String) m.get("name"), (String) m.get("email"),
                (String) m.get("subject"), (String) m.get("message"),
                (String) m.get("status"), (String) m.get("createdAt")
            ));
            maxMsg = Math.max(maxMsg, extractSeq(mid));
        }
        if (maxMsg > 0) contactCounter.set(maxMsg + 1);
    }

    private int extractSeq(String id) {
        if (id == null) return 0;
        int dash = id.lastIndexOf('-');
        if (dash < 0 || dash + 1 >= id.length()) return 0;
        try {
            return Integer.parseInt(id.substring(dash + 1));
        } catch (NumberFormatException ex) {
            return 0;
        }
    }

    // -------------------------------------------------------------------------
    // 9. Search Functionality
    // -------------------------------------------------------------------------

    /** Search flowers by flower name and/or category name or ID. */
    public List<Flower> searchFlowers(String nameQuery, String categoryQuery) {
        List<Flower> all = flowerService.getAllFlowers(null);
        List<Flower> matches = new ArrayList<>();

        String nameNeedle = nameQuery == null ? "" : nameQuery.trim().toLowerCase();
        String catNeedle = categoryQuery == null ? "" : categoryQuery.trim().toLowerCase();

        for (Flower flower : all) {
            boolean matchesName = nameNeedle.isEmpty()
                || flower.getName().toLowerCase().contains(nameNeedle)
                || flower.getDescription().toLowerCase().contains(nameNeedle);

            boolean matchesCategory = catNeedle.isEmpty()
                || flower.getCategoryName().toLowerCase().contains(catNeedle)
                || flower.getCategoryId().toLowerCase().equals(catNeedle);

            if (matchesName && matchesCategory) {
                matches.add(flower);
            }
        }
        return matches;
    }

    // -------------------------------------------------------------------------
    // 10. Filter Functionality
    // -------------------------------------------------------------------------

    /** Filter flowers by category, price range, availability, and minimum stock. */
    public List<Flower> filterFlowers(
        String category,
        Double minPrice,
        Double maxPrice,
        Boolean inStockOnly,
        Integer minStock,
        String sortBy
    ) {
        if (minPrice != null && maxPrice != null && minPrice > maxPrice) {
            throw new IllegalArgumentException("minPrice cannot be greater than maxPrice.");
        }

        List<Flower> source = flowerService.getAllFlowers(category);
        List<Flower> filtered = new ArrayList<>();

        for (Flower flower : source) {
            if (minPrice != null && flower.getPrice() < minPrice) {
                continue;
            }
            if (maxPrice != null && flower.getPrice() > maxPrice) {
                continue;
            }
            if (inStockOnly != null) {
                boolean available = flower.getStockQuantity() > 0;
                if (inStockOnly && !available) continue;
                if (!inStockOnly && available) continue;
            }
            if (minStock != null && flower.getStockQuantity() < minStock) {
                continue;
            }
            filtered.add(flower);
        }

        if ("price_asc".equalsIgnoreCase(sortBy)) {
            filtered.sort(Comparator.comparingDouble(Flower::getPrice));
        } else if ("price_desc".equalsIgnoreCase(sortBy)) {
            filtered.sort(Comparator.comparingDouble(Flower::getPrice).reversed());
        } else if ("stock_desc".equalsIgnoreCase(sortBy)) {
            filtered.sort(Comparator.comparingInt(Flower::getStockQuantity).reversed());
        }
        return filtered;
    }

    // -------------------------------------------------------------------------
    // 11. Shopping Cart Management
    // -------------------------------------------------------------------------

    private Map<String, CartItem> getOrCreateCart(String userEmail) {
        return cartsByUser.computeIfAbsent(userEmail.toLowerCase(), k -> Collections.synchronizedMap(new LinkedHashMap<>()));
    }

    public List<CartItem> getCartItems(String userEmail) {
        Map<String, CartItem> cart = getOrCreateCart(userEmail);
        List<CartItem> items = new ArrayList<>();
        synchronized (cart) {
            for (CartItem item : cart.values()) {
                // Keep price & name synced with FlowerService
                Flower latest = flowerService.findFlower(item.getFlowerId());
                if (latest != null) {
                    item.setFlowerName(latest.getName());
                    item.setUnitPrice(latest.getPrice());
                    item.setImagePath(latest.getImagePath());
                }
                items.add(item);
            }
        }
        return items;
    }

    public synchronized CartItem addToCart(String userEmail, String flowerRef, int quantity) {
        if (quantity <= 0) {
            throw new IllegalArgumentException("Quantity must be at least 1.");
        }
        Flower flower = flowerService.findFlower(flowerRef);
        if (flower == null) {
            throw new IllegalArgumentException("Flower not found.");
        }
        if (flower.getStockQuantity() <= 0) {
            throw new IllegalArgumentException(flower.getName() + " is currently Out of Stock.");
        }

        Map<String, CartItem> cart = getOrCreateCart(userEmail);
        CartItem existing = cart.get(flower.getFlowerId());
        int newQty = existing == null ? quantity : existing.getQuantity() + quantity;
        if (newQty > flower.getStockQuantity()) {
            throw new IllegalArgumentException(
                "Only " + flower.getStockQuantity() + " stems of " + flower.getName() + " available in stock."
            );
        }

        CartItem item = new CartItem(
            flower.getFlowerId(),
            flower.getName(),
            flower.getImagePath(),
            flower.getPrice(),
            newQty
        );
        cart.put(flower.getFlowerId(), item);
        syncUserToDb(userEmail);
        if (dbManager != null) {
            dbManager.saveCartItem(userEmail, flower.getFlowerId(), newQty);
        }
        return item;
    }

    public synchronized CartItem updateCartQuantity(String userEmail, String flowerRef, int quantity) {
        Flower flower = flowerService.findFlower(flowerRef);
        if (flower == null) {
            throw new IllegalArgumentException("Flower not found.");
        }
        Map<String, CartItem> cart = getOrCreateCart(userEmail);
        CartItem existing = cart.get(flower.getFlowerId());
        if (existing == null) {
            throw new IllegalArgumentException("This flower is not in your cart.");
        }
        if (quantity <= 0) {
            cart.remove(flower.getFlowerId());
            if (dbManager != null) {
                dbManager.deleteCartItem(userEmail, flower.getFlowerId());
            }
            return null;
        }
        if (quantity > flower.getStockQuantity()) {
            throw new IllegalArgumentException(
                "Insufficient stock for " + flower.getName() + ". Available: " + flower.getStockQuantity()
            );
        }
        existing.setQuantity(quantity);
        existing.setUnitPrice(flower.getPrice());
        existing.setFlowerName(flower.getName());
        syncUserToDb(userEmail);
        if (dbManager != null) {
            dbManager.saveCartItem(userEmail, flower.getFlowerId(), quantity);
        }
        return existing;
    }

    public synchronized boolean removeFromCart(String userEmail, String flowerRef) {
        Flower flower = flowerService.findFlower(flowerRef);
        String key = flower != null ? flower.getFlowerId() : flowerRef.trim().toUpperCase();
        Map<String, CartItem> cart = getOrCreateCart(userEmail);
        boolean removed = cart.remove(key) != null;
        if (removed && dbManager != null) {
            dbManager.deleteCartItem(userEmail, key);
        }
        return removed;
    }

    private Map<String, CustomBouquet> getOrCreateCustomBouquets(String userEmail) {
        return customBouquetsByUser.computeIfAbsent(userEmail.toLowerCase(), k -> Collections.synchronizedMap(new LinkedHashMap<>()));
    }

    public List<CustomBouquet> getCustomBouquetsInCart(String userEmail) {
        Map<String, CustomBouquet> map = getOrCreateCustomBouquets(userEmail);
        synchronized (map) {
            return new ArrayList<>(map.values());
        }
    }

    /**
     * Validate and save a custom bouquet into the customer's cart.
     * Parses stems specification format: "Red Rose:6:Crimson Red;Lotus:4:Sacred Pink"
     * (also supports comma separation) and computes authoritative INR price.
     */
    public synchronized CustomBouquet addCustomBouquetToCart(
        String userEmail,
        String stemsSpec,
        String sizeName,
        String wrappingName,
        String ribbonName,
        String greetingCardName,
        String customMessage,
        int quantity
    ) {
        if (!Validation.isNotBlank(stemsSpec)) {
            throw new IllegalArgumentException("Select at least one flower stem for your custom bouquet.");
        }
        if (quantity <= 0) {
            throw new IllegalArgumentException("Bouquet quantity must be at least 1.");
        }

        Double sizeCharge = CustomBouquet.resolveSizeCharge(sizeName);
        if (sizeCharge == null) {
            throw new IllegalArgumentException("Invalid bouquet size. Allowed: Small, Medium, Large, Premium.");
        }
        Double wrapCharge = CustomBouquet.resolveWrappingCharge(wrappingName);
        if (wrapCharge == null) {
            throw new IllegalArgumentException("Invalid wrapping style selected.");
        }
        Double ribbonCharge = CustomBouquet.resolveRibbonCharge(ribbonName);
        if (ribbonCharge == null) {
            throw new IllegalArgumentException("Invalid ribbon color selected.");
        }
        Double cardCharge = CustomBouquet.resolveCardCharge(greetingCardName);
        if (cardCharge == null) {
            throw new IllegalArgumentException("Invalid greeting card option selected.");
        }

        List<CustomBouquet.StemSelection> stemSelections = new ArrayList<>();
        String[] entries = stemsSpec.split("[;,]");
        for (String entry : entries) {
            String trimmed = entry.trim();
            if (trimmed.isEmpty()) continue;
            String[] parts = trimmed.split(":", 3);
            if (parts.length < 2) {
                throw new IllegalArgumentException("Invalid stem specification: " + trimmed);
            }
            String flowerRef = parts[0].trim();
            Integer stemQty = FlowerValidation.parseIntStrict(parts[1].trim());
            String color = parts.length >= 3 ? parts[2].trim() : "";

            if (stemQty == null || stemQty <= 0) {
                throw new IllegalArgumentException("Stem quantity must be positive for " + flowerRef);
            }
            Flower flower = flowerService.findFlower(flowerRef);
            if (flower == null) {
                throw new IllegalArgumentException("Flower not found: " + flowerRef);
            }
            int neededStems = stemQty * quantity;
            if (flower.getStockQuantity() < neededStems) {
                throw new IllegalArgumentException(
                    "Insufficient stock for " + flower.getName() + ". Available: " + flower.getStockQuantity()
                );
            }
            stemSelections.add(new CustomBouquet.StemSelection(
                flower.getFlowerId(), flower.getName(), color, stemQty, flower.getPrice()
            ));
        }

        if (stemSelections.isEmpty()) {
            throw new IllegalArgumentException("At least one valid flower stem is required.");
        }

        String bouquetId = String.format("BQT-%04d", bouquetCounter.getAndIncrement());
        CustomBouquet bouquet = addCustomBouquetRecordFromParams(
            userEmail, bouquetId, stemsSpec, sizeName, wrappingName, ribbonName, greetingCardName, customMessage, quantity
        );
        syncUserToDb(userEmail);
        if (dbManager != null && !bouquet.getStems().isEmpty()) {
            String primaryFlowerId = bouquet.getStems().get(0).getFlowerId();
            dbManager.saveCustomBouquetCartItem(
                userEmail,
                primaryFlowerId,
                bouquetId,
                quantity,
                serializeCustomBouquet(stemsSpec, sizeName, wrappingName, ribbonName, greetingCardName, customMessage)
            );
        }
        return bouquet;
    }

    private CustomBouquet addCustomBouquetRecordFromParams(
        String userEmail,
        String bouquetId,
        String stemsSpec,
        String sizeName,
        String wrappingName,
        String ribbonName,
        String greetingCardName,
        String customMessage,
        int quantity
    ) {
        Double sizeCharge = CustomBouquet.resolveSizeCharge(sizeName);
        if (sizeCharge == null) sizeCharge = 80.0;
        Double wrapCharge = CustomBouquet.resolveWrappingCharge(wrappingName);
        if (wrapCharge == null) wrapCharge = 75.0;
        Double ribbonCharge = CustomBouquet.resolveRibbonCharge(ribbonName);
        if (ribbonCharge == null) ribbonCharge = 15.0;
        Double cardCharge = CustomBouquet.resolveCardCharge(greetingCardName);
        if (cardCharge == null) cardCharge = 0.0;

        List<CustomBouquet.StemSelection> parsedStems = new ArrayList<>();
        for (String entry : stemsSpec.split("[;,]")) {
            String trimmed = entry.trim();
            if (trimmed.isEmpty()) continue;
            String[] parts = trimmed.split(":", 3);
            if (parts.length < 2) continue;
            Flower f = flowerService.findFlower(parts[0].trim());
            Integer sQty = FlowerValidation.parseIntStrict(parts[1].trim());
            if (f != null && sQty != null && sQty > 0) {
                parsedStems.add(new CustomBouquet.StemSelection(
                    f.getFlowerId(), f.getName(), parts.length >= 3 ? parts[2].trim() : "", sQty, f.getPrice()
                ));
            }
        }
        if (parsedStems.isEmpty()) {
            throw new IllegalArgumentException("At least one valid flower stem is required.");
        }
        String cleanCard = Validation.isNotBlank(greetingCardName) ? greetingCardName.trim() : "No Greeting Card";
        CustomBouquet bouquet = new CustomBouquet(
            bouquetId,
            "Custom " + sizeName.trim() + " Bouquet",
            parsedStems,
            sizeName.trim(),
            sizeCharge,
            wrappingName.trim(),
            wrapCharge,
            ribbonName.trim(),
            ribbonCharge,
            cleanCard,
            cardCharge,
            customMessage == null ? "" : customMessage.trim(),
            quantity
        );
        getOrCreateCustomBouquets(userEmail).put(bouquetId, bouquet);
        return bouquet;
    }

    private String serializeCustomBouquet(
        String stemsSpec,
        String sizeName,
        String wrappingName,
        String ribbonName,
        String greetingCardName,
        String customMessage
    ) {
        return "stems=" + URLEncoder.encode(stemsSpec == null ? "" : stemsSpec, StandardCharsets.UTF_8)
            + "&size=" + URLEncoder.encode(sizeName == null ? "Medium" : sizeName, StandardCharsets.UTF_8)
            + "&wrapping=" + URLEncoder.encode(wrappingName == null ? "Premium Wrapping" : wrappingName, StandardCharsets.UTF_8)
            + "&ribbon=" + URLEncoder.encode(ribbonName == null ? "Blush Pink" : ribbonName, StandardCharsets.UTF_8)
            + "&card=" + URLEncoder.encode(greetingCardName == null ? "None" : greetingCardName, StandardCharsets.UTF_8)
            + "&message=" + URLEncoder.encode(customMessage == null ? "" : customMessage, StandardCharsets.UTF_8);
    }

    public synchronized boolean removeCustomBouquetFromCart(String userEmail, String bouquetId) {
        String key = bouquetId.trim().toUpperCase();
        boolean removed = getOrCreateCustomBouquets(userEmail).remove(key) != null;
        if (removed && dbManager != null) {
            dbManager.deleteCustomBouquetCartItem(userEmail, key);
        }
        return removed;
    }

    public synchronized void clearCart(String userEmail) {
        getOrCreateCart(userEmail).clear();
        getOrCreateCustomBouquets(userEmail).clear();
        if (dbManager != null) {
            dbManager.deleteCartItem(userEmail, null);
        }
    }

    public double calculateCartTotal(String userEmail) {
        double total = 0;
        for (CartItem item : getCartItems(userEmail)) {
            total += item.getLineTotal();
        }
        for (CustomBouquet bq : getCustomBouquetsInCart(userEmail)) {
            total += bq.getTotalPrice();
        }
        return total;
    }

    // -------------------------------------------------------------------------
    // 12. Wishlist Management
    // -------------------------------------------------------------------------

    private Map<String, WishlistItem> getOrCreateWishlist(String userEmail) {
        return wishlistsByUser.computeIfAbsent(userEmail.toLowerCase(), k -> Collections.synchronizedMap(new LinkedHashMap<>()));
    }

    public synchronized WishlistItem addToWishlist(String userEmail, String flowerRef) {
        Flower flower = flowerService.findFlower(flowerRef);
        if (flower == null) {
            throw new IllegalArgumentException("Flower not found.");
        }
        Map<String, WishlistItem> wishlist = getOrCreateWishlist(userEmail);
        WishlistItem item = new WishlistItem(
            flower.getFlowerId(),
            flower.getName(),
            flower.getCategoryName(),
            flower.getImagePath(),
            flower.getPrice(),
            flower.getStockStatus(),
            LocalDateTime.now().format(TS_FMT)
        );
        wishlist.put(flower.getFlowerId(), item);
        syncUserToDb(userEmail);
        if (dbManager != null) {
            dbManager.addWishlistItem(userEmail, flower.getFlowerId());
        }
        return item;
    }

    public synchronized boolean removeFromWishlist(String userEmail, String flowerRef) {
        Flower flower = flowerService.findFlower(flowerRef);
        String key = flower != null ? flower.getFlowerId() : flowerRef.trim().toUpperCase();
        boolean removed = getOrCreateWishlist(userEmail).remove(key) != null;
        if (removed && dbManager != null) {
            dbManager.removeWishlistItem(userEmail, key);
        }
        return removed;
    }

    public List<WishlistItem> getWishlist(String userEmail) {
        Map<String, WishlistItem> wishlist = getOrCreateWishlist(userEmail);
        List<WishlistItem> refreshed = new ArrayList<>();
        synchronized (wishlist) {
            for (WishlistItem old : wishlist.values()) {
                Flower latest = flowerService.findFlower(old.getFlowerId());
                if (latest != null) {
                    refreshed.add(new WishlistItem(
                        latest.getFlowerId(),
                        latest.getName(),
                        latest.getCategoryName(),
                        latest.getImagePath(),
                        latest.getPrice(),
                        latest.getStockStatus(),
                        old.getAddedAt()
                    ));
                } else {
                    refreshed.add(old);
                }
            }
        }
        return refreshed;
    }

    // -------------------------------------------------------------------------
    // 17. Coupon & Discount Management
    // -------------------------------------------------------------------------

    public List<Coupon> getAllCoupons(boolean includeInactiveOrExpired) {
        List<Coupon> result = new ArrayList<>();
        synchronized (couponsByCode) {
            for (Coupon coupon : couponsByCode.values()) {
                if (includeInactiveOrExpired || (coupon.isActive() && !coupon.isExpired())) {
                    result.add(coupon);
                }
            }
        }
        return result;
    }

    public synchronized Coupon createCoupon(
        String code,
        String discountType,
        double discountValue,
        double minOrderAmount,
        LocalDate expiryDate
    ) {
        if (!Validation.isNotBlank(code) || code.trim().length() < 3) {
            throw new IllegalArgumentException("Coupon code must be at least 3 characters.");
        }
        String normalizedCode = code.trim().toUpperCase();
        if (couponsByCode.containsKey(normalizedCode)) {
            throw new IllegalArgumentException("Coupon code already exists.");
        }
        if (!"PERCENT".equalsIgnoreCase(discountType) && !"FLAT".equalsIgnoreCase(discountType)) {
            throw new IllegalArgumentException("discountType must be PERCENT or FLAT.");
        }
        if (discountValue <= 0) {
            throw new IllegalArgumentException("Discount value must be greater than 0.");
        }
        if ("PERCENT".equalsIgnoreCase(discountType) && discountValue > 90) {
            throw new IllegalArgumentException("Percentage discount cannot exceed 90%.");
        }
        if (minOrderAmount < 0) {
            throw new IllegalArgumentException("Minimum order amount cannot be negative.");
        }
        if (expiryDate == null || expiryDate.isBefore(LocalDate.now())) {
            throw new IllegalArgumentException("Coupon expiryDate must be today or a future date (YYYY-MM-DD).");
        }

        String id = String.format("CPN-%03d", couponCounter.getAndIncrement());
        Coupon coupon = new Coupon(id, normalizedCode, discountType, discountValue, minOrderAmount, expiryDate, true);
        couponsByCode.put(normalizedCode, coupon);
        if (dbManager != null) {
            dbManager.saveCoupon(id, normalizedCode, coupon.getDiscountType(), discountValue, minOrderAmount, expiryDate, true);
        }
        return coupon;
    }

    public synchronized Coupon updateCoupon(String code, Boolean active, LocalDate newExpiryDate, Double newDiscountValue) {
        if (!Validation.isNotBlank(code)) {
            throw new IllegalArgumentException("Coupon code is required.");
        }
        Coupon coupon = couponsByCode.get(code.trim().toUpperCase());
        if (coupon == null) {
            throw new IllegalArgumentException("Coupon not found.");
        }
        if (active != null) {
            coupon.setActive(active);
        }
        if (newExpiryDate != null) {
            coupon.setExpiryDate(newExpiryDate);
        }
        if (newDiscountValue != null) {
            if (newDiscountValue <= 0) {
                throw new IllegalArgumentException("Discount value must be positive.");
            }
            coupon.setDiscountValue(newDiscountValue);
        }
        if (dbManager != null) {
            dbManager.saveCoupon(
                coupon.getCouponId(),
                coupon.getCode(),
                coupon.getDiscountType(),
                coupon.getDiscountValue(),
                coupon.getMinOrderAmount(),
                coupon.getExpiryDate(),
                coupon.isActive()
            );
        }
        return coupon;
    }

    public synchronized boolean deleteCoupon(String code) {
        if (!Validation.isNotBlank(code)) {
            throw new IllegalArgumentException("Coupon code is required.");
        }
        Coupon removed = couponsByCode.remove(code.trim().toUpperCase());
        if (removed == null) {
            throw new IllegalArgumentException("Coupon not found.");
        }
        if (dbManager != null) {
            dbManager.deleteCoupon(removed.getCouponId());
        }
        return true;
    }

    public Coupon validateAndResolveCoupon(String code, double subtotal) {
        if (!Validation.isNotBlank(code)) {
            throw new IllegalArgumentException("Coupon code is required.");
        }
        Coupon coupon = couponsByCode.get(code.trim().toUpperCase());
        if (coupon == null) {
            throw new IllegalArgumentException("Invalid coupon code.");
        }
        if (!coupon.isActive()) {
            throw new IllegalArgumentException("This coupon is currently inactive.");
        }
        if (coupon.isExpired()) {
            throw new IllegalArgumentException("This coupon has expired on " + coupon.getExpiryDate() + ".");
        }
        if (subtotal < coupon.getMinOrderAmount()) {
            throw new IllegalArgumentException(
                "Minimum order of " + FlowerValidation.formatRupees(coupon.getMinOrderAmount()) + " required for this coupon."
            );
        }
        return coupon;
    }

    // -------------------------------------------------------------------------
    // 18. Customer Address Management
    // -------------------------------------------------------------------------

    private Map<String, CustomerAddress> getOrCreateAddresses(String userEmail) {
        return addressesByUser.computeIfAbsent(userEmail.toLowerCase(), k -> Collections.synchronizedMap(new LinkedHashMap<>()));
    }

    public List<CustomerAddress> getAddresses(String userEmail) {
        Map<String, CustomerAddress> map = getOrCreateAddresses(userEmail);
        synchronized (map) {
            return new ArrayList<>(map.values());
        }
    }

    public CustomerAddress getDefaultAddress(String userEmail) {
        for (CustomerAddress addr : getAddresses(userEmail)) {
            if (addr.isDefault()) return addr;
        }
        List<CustomerAddress> all = getAddresses(userEmail);
        return all.isEmpty() ? null : all.get(0);
    }

    public synchronized CustomerAddress addAddress(
        String userEmail,
        String fullName,
        String phone,
        String streetAddress,
        String landmark,
        String city,
        String state,
        String pincode,
        String addressType,
        boolean makeDefault
    ) {
        if (!Validation.isValidName(fullName)) {
            throw new IllegalArgumentException("Full name must be at least 2 characters.");
        }
        if (!Validation.isValidPhone(phone)) {
            throw new IllegalArgumentException("Please enter a valid 10-digit Indian phone number.");
        }
        if (!Validation.isNotBlank(streetAddress) || streetAddress.trim().length() < 5) {
            throw new IllegalArgumentException("Street address must be at least 5 characters.");
        }
        if (!Validation.isNotBlank(city) || !Validation.isNotBlank(state)) {
            throw new IllegalArgumentException("City and state are required.");
        }
        if (!SystemValidation.isValidPincode(pincode)) {
            throw new IllegalArgumentException("Please enter a valid 6-digit Indian pincode.");
        }

        Map<String, CustomerAddress> userAddrs = getOrCreateAddresses(userEmail);
        boolean shouldDefault = makeDefault || userAddrs.isEmpty();
        if (shouldDefault) {
            synchronized (userAddrs) {
                for (CustomerAddress existing : userAddrs.values()) {
                    existing.setDefault(false);
                }
            }
        }

        String id = String.format("ADR-%04d", addressCounter.getAndIncrement());
        CustomerAddress address = new CustomerAddress(
            id,
            userEmail.toLowerCase(),
            fullName.trim(),
            Validation.normalizePhone(phone),
            streetAddress.trim(),
            landmark == null ? "" : landmark.trim(),
            city.trim(),
            state.trim(),
            pincode.trim(),
            Validation.isNotBlank(addressType) ? addressType.trim() : "Home",
            shouldDefault
        );
        userAddrs.put(id, address);
        syncUserToDb(userEmail);
        if (dbManager != null) {
            dbManager.saveAddress(
                id, userEmail, address.getFullName(), address.getPhone(), address.getStreetAddress(),
                address.getLandmark(), address.getCity(), address.getState(), address.getPincode(),
                address.getAddressType(), address.isDefault()
            );
        }
        return address;
    }

    public synchronized CustomerAddress editAddress(
        String userEmail,
        String addressId,
        String fullName,
        String phone,
        String streetAddress,
        String landmark,
        String city,
        String state,
        String pincode,
        String addressType,
        Boolean makeDefault
    ) {
        Map<String, CustomerAddress> userAddrs = getOrCreateAddresses(userEmail);
        CustomerAddress addr = userAddrs.get(addressId.trim().toUpperCase());
        if (addr == null) {
            throw new IllegalArgumentException("Address not found for this customer.");
        }
        if (fullName != null) {
            if (!Validation.isValidName(fullName)) throw new IllegalArgumentException("Full name is invalid.");
            addr.setFullName(fullName.trim());
        }
        if (phone != null) {
            if (!Validation.isValidPhone(phone)) throw new IllegalArgumentException("Phone number is invalid.");
            addr.setPhone(Validation.normalizePhone(phone));
        }
        if (streetAddress != null) {
            if (streetAddress.trim().length() < 5) throw new IllegalArgumentException("Street address is too short.");
            addr.setStreetAddress(streetAddress.trim());
        }
        if (landmark != null) addr.setLandmark(landmark.trim());
        if (city != null && Validation.isNotBlank(city)) addr.setCity(city.trim());
        if (state != null && Validation.isNotBlank(state)) addr.setState(state.trim());
        if (pincode != null) {
            if (!SystemValidation.isValidPincode(pincode)) throw new IllegalArgumentException("Invalid 6-digit pincode.");
            addr.setPincode(pincode.trim());
        }
        if (addressType != null && Validation.isNotBlank(addressType)) addr.setAddressType(addressType.trim());
        if (makeDefault != null && makeDefault) {
            setDefaultAddress(userEmail, addr.getAddressId());
            return addr;
        }
        if (dbManager != null) {
            dbManager.saveAddress(
                addr.getAddressId(), userEmail, addr.getFullName(), addr.getPhone(), addr.getStreetAddress(),
                addr.getLandmark(), addr.getCity(), addr.getState(), addr.getPincode(),
                addr.getAddressType(), addr.isDefault()
            );
        }
        return addr;
    }

    public synchronized CustomerAddress setDefaultAddress(String userEmail, String addressId) {
        Map<String, CustomerAddress> userAddrs = getOrCreateAddresses(userEmail);
        CustomerAddress target = userAddrs.get(addressId.trim().toUpperCase());
        if (target == null) {
            throw new IllegalArgumentException("Address not found.");
        }
        synchronized (userAddrs) {
            for (CustomerAddress addr : userAddrs.values()) {
                addr.setDefault(addr.getAddressId().equals(target.getAddressId()));
            }
        }
        syncUserToDb(userEmail);
        if (dbManager != null) {
            dbManager.saveAddress(
                target.getAddressId(), userEmail, target.getFullName(), target.getPhone(),
                target.getStreetAddress(), target.getLandmark(), target.getCity(),
                target.getState(), target.getPincode(), target.getAddressType(), true
            );
        }
        return target;
    }

    public synchronized boolean deleteAddress(String userEmail, String addressId) {
        Map<String, CustomerAddress> userAddrs = getOrCreateAddresses(userEmail);
        String key = addressId.trim().toUpperCase();
        CustomerAddress removed = userAddrs.remove(key);
        if (removed == null) {
            throw new IllegalArgumentException("Address not found.");
        }
        if (removed.isDefault() && !userAddrs.isEmpty()) {
            CustomerAddress nextFirst = userAddrs.values().iterator().next();
            nextFirst.setDefault(true);
            if (dbManager != null) {
                dbManager.saveAddress(
                    nextFirst.getAddressId(), userEmail, nextFirst.getFullName(), nextFirst.getPhone(),
                    nextFirst.getStreetAddress(), nextFirst.getLandmark(), nextFirst.getCity(),
                    nextFirst.getState(), nextFirst.getPincode(), nextFirst.getAddressType(), true
                );
            }
        }
        if (dbManager != null) {
            dbManager.deleteAddress(key);
        }
        return true;
    }

    // -------------------------------------------------------------------------
    // 13, 14, 15, 16, 21, 22. Order Placement, Tracking, Cancellation, Payment & Invoice
    // -------------------------------------------------------------------------

    /**
     * Place an order from the customer's shopping cart (or explicit flowerId + quantity).
     * Validates address, stock, and coupon; deducts stock atomically; creates payment (COD supported),
     * generates unique order ID and invoice number; persists JDBC transaction; sends confirmation email.
     */
    public synchronized Order placeOrder(
        String userEmail,
        String addressId,
        String directAddress,
        String flowerIdIfDirect,
        Integer quantityIfDirect,
        String couponCode,
        String paymentMethod
    ) {
        User customer = userService.getUserByEmail(userEmail);
        if (customer == null) {
            throw new IllegalStateException("Customer account not found.");
        }

        // Resolve delivery address
        String resolvedAddressId = "";
        String resolvedAddressText;
        if (Validation.isNotBlank(addressId)) {
            CustomerAddress saved = getOrCreateAddresses(userEmail).get(addressId.trim().toUpperCase());
            if (saved == null) {
                throw new IllegalArgumentException("Selected delivery address not found.");
            }
            resolvedAddressId = saved.getAddressId();
            resolvedAddressText = saved.toFormattedAddress();
        } else if (Validation.isNotBlank(directAddress)) {
            if (directAddress.trim().length() < 8) {
                throw new IllegalArgumentException("Delivery address must be at least 8 characters.");
            }
            resolvedAddressText = directAddress.trim();
        } else {
            CustomerAddress defaultAddr = getDefaultAddress(userEmail);
            if (defaultAddr == null) {
                throw new IllegalArgumentException("Please provide a deliveryAddress or save an address first.");
            }
            resolvedAddressId = defaultAddr.getAddressId();
            resolvedAddressText = defaultAddr.toFormattedAddress();
        }

        // Gather order items (including stems + add-ons from any Custom Bouquets in cart)
        List<OrderItem> orderItems = new ArrayList<>();
        Map<String, Integer> combinedStemRequirements = new LinkedHashMap<>();
        double bouquetAddonCharges = 0.0;
        StringBuilder bouquetDetailsBuilder = new StringBuilder();
        boolean orderedFromCart = false;

        if (Validation.isNotBlank(flowerIdIfDirect)) {
            int qty = quantityIfDirect == null ? 1 : quantityIfDirect;
            if (qty <= 0) {
                throw new IllegalArgumentException("Order quantity must be at least 1.");
            }
            Flower flower = flowerService.findFlower(flowerIdIfDirect);
            if (flower == null) {
                throw new IllegalArgumentException("Flower not found.");
            }
            combinedStemRequirements.put(flower.getFlowerId(), qty);
            orderItems.add(new OrderItem(flower.getFlowerId(), flower.getName(), qty, flower.getPrice()));
        } else {
            List<CartItem> cartItems = getCartItems(userEmail);
            List<CustomBouquet> customBouquets = getCustomBouquetsInCart(userEmail);
            if (cartItems.isEmpty() && customBouquets.isEmpty()) {
                throw new IllegalArgumentException("Your shopping cart is empty. Add flowers before placing an order.");
            }
            orderedFromCart = true;
            for (CartItem ci : cartItems) {
                Flower flower = flowerService.findFlower(ci.getFlowerId());
                if (flower == null) {
                    throw new IllegalArgumentException("Flower in cart no longer exists: " + ci.getFlowerId());
                }
                combinedStemRequirements.merge(flower.getFlowerId(), ci.getQuantity(), Integer::sum);
                orderItems.add(new OrderItem(flower.getFlowerId(), flower.getName(), ci.getQuantity(), flower.getPrice()));
            }
            for (CustomBouquet bq : customBouquets) {
                if (bouquetDetailsBuilder.length() > 0) bouquetDetailsBuilder.append(" || ");
                bouquetDetailsBuilder.append(bq.toOrderSummaryText());
                bouquetAddonCharges += bq.getTotalAddonCharges();
                for (CustomBouquet.StemSelection stem : bq.getStems()) {
                    Flower flower = flowerService.findFlower(stem.getFlowerId());
                    if (flower == null) {
                        throw new IllegalArgumentException("Flower in custom bouquet no longer exists: " + stem.getFlowerName());
                    }
                    int needed = stem.getQuantity() * bq.getQuantity();
                    combinedStemRequirements.merge(flower.getFlowerId(), needed, Integer::sum);
                    orderItems.add(new OrderItem(
                        flower.getFlowerId(),
                        flower.getName() + " (Bouquet)",
                        needed,
                        flower.getPrice()
                    ));
                }
            }
        }

        // Verify combined flower stock before reducing anything
        for (Map.Entry<String, Integer> req : combinedStemRequirements.entrySet()) {
            Flower flower = flowerService.findFlower(req.getKey());
            if (flower == null || flower.getStockQuantity() < req.getValue()) {
                throw new IllegalArgumentException(
                    "Insufficient stock for " + (flower != null ? flower.getName() : req.getKey())
                    + ". Available: " + (flower != null ? flower.getStockQuantity() : 0)
                );
            }
        }

        double subtotal = bouquetAddonCharges;
        for (OrderItem oi : orderItems) {
            subtotal += oi.getLineTotal();
        }
        String bouquetDetails = bouquetDetailsBuilder.toString();

        double discountAmount = 0;
        String appliedCoupon = "";
        if (Validation.isNotBlank(couponCode)) {
            Coupon coupon = validateAndResolveCoupon(couponCode, subtotal);
            discountAmount = coupon.calculateDiscount(subtotal);
            appliedCoupon = coupon.getCode();
        }
        double totalAmount = Math.max(0.0, Math.round((subtotal - discountAmount) * 100.0) / 100.0);

        String method = Validation.isNotBlank(paymentMethod) ? paymentMethod.trim().toUpperCase() : "COD";
        if (!"COD".equals(method) && !"RAZORPAY".equals(method) && !"ONLINE_FUTURE".equals(method)) {
            throw new IllegalArgumentException("Supported paymentMethod: COD, RAZORPAY, or ONLINE_FUTURE.");
        }
        String initialOrderStatus = "RAZORPAY".equals(method) ? "PAYMENT_PENDING" : "PLACED";
        String initialPaymentStatus = "COD".equals(method) ? "PENDING" : ("RAZORPAY".equals(method) ? "PENDING" : "PENDING_GATEWAY");
        String paymentNote = "COD".equals(method)
            ? "Cash on Delivery selected. Pay upon flower delivery."
            : ("RAZORPAY".equals(method)
                ? "Awaiting Razorpay signature verification before confirming order."
                : "Online payment gateway requires live gateway credentials.");

        // Generate unique Order ID and Invoice Number
        int seq = orderCounter.getAndIncrement();
        String dateToken = LocalDate.now().format(ID_DATE_FMT);
        String orderId = String.format("ORD-%s-%04d", dateToken, seq);
        String invoiceNumber = String.format("INV-%s-%04d", dateToken, seq);
        String paymentId = String.format("PAY-%s-%04d", dateToken, paymentCounter.getAndIncrement());
        String txPrefix = "COD".equals(method) ? "COD-" : ("RAZORPAY".equals(method) ? "RZP-" : "FUT-");
        String txRef = txPrefix + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        String nowTs = LocalDateTime.now().format(TS_FMT);

        // Reduce stock in FlowerService
        for (Map.Entry<String, Integer> req : combinedStemRequirements.entrySet()) {
            flowerService.reduceStock(req.getKey(), req.getValue());
        }

        Order order = new Order(
            orderId,
            customer.getEmail(),
            customer.getName(),
            resolvedAddressId,
            resolvedAddressText,
            orderItems,
            subtotal,
            discountAmount,
            bouquetAddonCharges,
            appliedCoupon,
            totalAmount,
            bouquetDetails,
            invoiceNumber,
            initialOrderStatus,
            method,
            initialPaymentStatus,
            LocalDate.now(),
            nowTs
        );

        Payment payment = new Payment(
            paymentId,
            orderId,
            customer.getEmail(),
            method,
            totalAmount,
            initialPaymentStatus,
            txRef,
            paymentNote,
            nowTs
        );

        ordersById.put(orderId, order);
        ordersByInvoice.put(invoiceNumber, order);
        paymentsByOrderId.put(orderId, payment);

        if (orderedFromCart) {
            getOrCreateCart(userEmail).clear();
            getOrCreateCustomBouquets(userEmail).clear();
        }

        // Sync order + stock + payment transaction to MySQL via JDBC if connected
        syncUserToDb(userEmail);
        if (dbManager != null && dbManager.isDbAvailable()) {
            List<Map<String, Object>> dbItems = toDbItemList(orderItems);
            dbManager.savePlacedOrderTransaction(
                orderId, customer.getEmail(), resolvedAddressId, resolvedAddressText,
                appliedCoupon, subtotal, discountAmount, bouquetAddonCharges, totalAmount,
                bouquetDetails, invoiceNumber, initialOrderStatus, dbItems, paymentId, method,
                initialPaymentStatus, txRef, paymentNote
            );
        }

        // Send Order Confirmation, Payment Status & Admin Alert Notifications
        emailService.sendOrderConfirmation(customer.getEmail(), customer.getName(), orderId, invoiceNumber, totalAmount);
        emailService.sendPaymentStatusNotification(customer.getEmail(), orderId, method, initialPaymentStatus, totalAmount);
        emailService.sendAdminOrderNotification(orderId, customer.getEmail(), initialOrderStatus, totalAmount);
        SystemValidation.logSystemEvent("ORDER_PLACED", orderId + " by " + customer.getEmail() + " total=" + totalAmount);
        return order;
    }

    private List<Map<String, Object>> toDbItemList(List<OrderItem> items) {
        List<Map<String, Object>> list = new ArrayList<>();
        for (OrderItem oi : items) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("flowerId", oi.getFlowerId());
            m.put("flowerName", oi.getFlowerName());
            m.put("quantity", oi.getQuantity());
            m.put("unitPrice", oi.getUnitPrice());
            m.put("lineTotal", oi.getLineTotal());
            list.add(m);
        }
        return list;
    }

    public Order getOrderById(String orderId) {
        if (!Validation.isNotBlank(orderId)) return null;
        return ordersById.get(orderId.trim().toUpperCase());
    }

    public List<Order> getOrdersForCaller(String callerIdentity) {
        List<Order> result = new ArrayList<>();
        synchronized (ordersById) {
            for (Order order : ordersById.values()) {
                if ("ADMIN".equals(callerIdentity) || order.getUserEmail().equalsIgnoreCase(callerIdentity)) {
                    result.add(order);
                }
            }
        }
        return result;
    }

    /** Admin updates order delivery progress. */
    public synchronized Order updateOrderStatus(String orderId, String newStatus) {
        Order order = getOrderById(orderId);
        if (order == null) {
            throw new IllegalArgumentException("Order not found.");
        }
        if ("CANCELLED".equalsIgnoreCase(order.getStatus())) {
            throw new IllegalArgumentException("Cannot update status of a cancelled order.");
        }
        String normalized = newStatus == null ? "" : newStatus.trim().toUpperCase();
        if (!"PLACED".equals(normalized) && !"CONFIRMED".equals(normalized)
            && !"PACKED".equals(normalized) && !"OUT_FOR_DELIVERY".equals(normalized)
            && !"DELIVERED".equals(normalized)) {
            throw new IllegalArgumentException(
                "Invalid order status. Allowed: PLACED, CONFIRMED, PACKED, OUT_FOR_DELIVERY, DELIVERED."
            );
        }
        order.setStatus(normalized);
        order.setUpdatedAt(LocalDateTime.now().format(TS_FMT));
        if (dbManager != null) {
            dbManager.updateOrderStatus(order.getOrderId(), normalized);
        }
        return order;
    }

    /** Cancel an eligible order and restore flower stock automatically. */
    public synchronized Order cancelOrder(String orderId, String callerIdentity) {
        Order order = getOrderById(orderId);
        if (order == null) {
            throw new IllegalArgumentException("Order not found.");
        }
        if (!"ADMIN".equals(callerIdentity) && !order.getUserEmail().equalsIgnoreCase(callerIdentity)) {
            throw new SecurityException("You are not authorized to cancel this order.");
        }
        if ("CANCELLED".equalsIgnoreCase(order.getStatus())) {
            throw new IllegalArgumentException("Order " + order.getOrderId() + " is already cancelled.");
        }
        if ("DELIVERED".equalsIgnoreCase(order.getStatus()) || "OUT_FOR_DELIVERY".equalsIgnoreCase(order.getStatus())) {
            throw new IllegalArgumentException("Orders that are " + order.getStatus() + " cannot be cancelled.");
        }

        // Restore stock for each ordered flower
        for (OrderItem item : order.getItems()) {
            Flower existing = flowerService.findFlower(item.getFlowerId());
            if (existing != null) {
                flowerService.addStock(item.getFlowerId(), item.getQuantity());
            }
        }

        String nowTs = LocalDateTime.now().format(TS_FMT);
        order.setStatus("CANCELLED");
        order.setUpdatedAt(nowTs);

        Payment payment = paymentsByOrderId.get(order.getOrderId());
        String newPayStatus = "PAID".equalsIgnoreCase(order.getPaymentStatus()) ? "REFUNDED" : "CANCELLED";
        order.setPaymentStatus(newPayStatus);
        if (payment != null) {
            payment.setPaymentStatus(newPayStatus);
            payment.setPaymentNote("Order cancelled; payment marked as " + newPayStatus + ".");
            payment.setUpdatedAt(nowTs);
        }

        if (dbManager != null && dbManager.isDbAvailable()) {
            dbManager.cancelOrderTransaction(order.getOrderId(), newPayStatus, toDbItemList(order.getItems()));
        }

        emailService.sendOrderCancellation(order.getUserEmail(), order.getCustomerName(), order.getOrderId(), order.getTotalAmount());
        emailService.sendPaymentStatusNotification(order.getUserEmail(), order.getOrderId(), order.getPaymentMethod(), newPayStatus, order.getTotalAmount());
        emailService.sendAdminOrderNotification(order.getOrderId(), order.getUserEmail(), "CANCELLED", order.getTotalAmount());
        SystemValidation.logSystemEvent("ORDER_CANCELLED", order.getOrderId() + " stock restored.");
        return order;
    }

    // -------------------------------------------------------------------------
    // 16. Payment Management
    // -------------------------------------------------------------------------

    public Payment getPaymentByOrderId(String orderId) {
        if (!Validation.isNotBlank(orderId)) return null;
        return paymentsByOrderId.get(orderId.trim().toUpperCase());
    }

    public List<Payment> getPaymentsForCaller(String callerIdentity) {
        List<Payment> list = new ArrayList<>();
        synchronized (paymentsByOrderId) {
            for (Payment p : paymentsByOrderId.values()) {
                if ("ADMIN".equals(callerIdentity) || p.getUserEmail().equalsIgnoreCase(callerIdentity)) {
                    list.add(p);
                }
            }
        }
        return list;
    }

    public synchronized Payment updatePaymentStatus(String orderId, String newPaymentStatus, String note) {
        Order order = getOrderById(orderId);
        Payment payment = getPaymentByOrderId(orderId);
        if (order == null || payment == null) {
            throw new IllegalArgumentException("Payment or Order not found for orderId.");
        }
        String normalized = newPaymentStatus == null ? "" : newPaymentStatus.trim().toUpperCase();
        if (!"PENDING".equals(normalized) && !"PAID".equals(normalized)
            && !"FAILED".equals(normalized) && !"CANCELLED".equals(normalized)
            && !"REFUNDED".equals(normalized)) {
            throw new IllegalArgumentException("Invalid paymentStatus. Allowed: PENDING, PAID, FAILED, CANCELLED, REFUNDED.");
        }
        String nowTs = LocalDateTime.now().format(TS_FMT);
        payment.setPaymentStatus(normalized);
        if (Validation.isNotBlank(note)) {
            payment.setPaymentNote(note.trim());
        }
        payment.setUpdatedAt(nowTs);
        order.setPaymentStatus(normalized);
        order.setUpdatedAt(nowTs);

        if (dbManager != null) {
            dbManager.updatePaymentStatus(order.getOrderId(), normalized, payment.getPaymentNote());
        }
        emailService.sendPaymentStatusNotification(order.getUserEmail(), order.getOrderId(), payment.getPaymentMethod(), normalized, payment.getAmount());
        return payment;
    }

    /** Complete an online Razorpay payment ONLY after backend HMAC-SHA256 signature verification succeeds. */
    public synchronized Payment completeVerifiedOnlinePayment(
        String orderId,
        String callerEmail,
        String razorpayPaymentId
    ) {
        Order order = getOrderById(orderId);
        Payment payment = getPaymentByOrderId(orderId);
        if (order == null || payment == null) {
            throw new IllegalArgumentException("Order or payment record not found.");
        }
        if (!"ADMIN".equals(callerEmail) && !order.getUserEmail().equalsIgnoreCase(callerEmail)) {
            throw new SecurityException("Not authorized to confirm payment for this order.");
        }
        String nowTs = LocalDateTime.now().format(TS_FMT);
        String txRef = Validation.isNotBlank(razorpayPaymentId) ? razorpayPaymentId.trim() : payment.getTransactionRef();
        String note = "Verified Razorpay online payment (" + txRef + ").";

        payment.setPaymentMethod("RAZORPAY");
        payment.setPaymentStatus("PAID");
        payment.setPaymentNote(note);
        payment.setUpdatedAt(nowTs);

        order.setPaymentMethod("RAZORPAY");
        order.setPaymentStatus("PAID");
        order.setStatus("CONFIRMED");
        order.setUpdatedAt(nowTs);

        if (dbManager != null) {
            dbManager.completeVerifiedPaymentTransaction(order.getOrderId(), "PAID", txRef, note, "CONFIRMED");
        }
        emailService.sendPaymentStatusNotification(order.getUserEmail(), order.getOrderId(), "RAZORPAY", "PAID", payment.getAmount());
        emailService.sendAdminOrderNotification(order.getOrderId(), order.getUserEmail(), "PAYMENT_PAID", payment.getAmount());
        return payment;
    }

    /** Handle failed or cancelled online payment attempts without ever marking the order paid. */
    public synchronized Payment recordFailedOnlinePayment(
        String orderId,
        String callerEmail,
        String failureStatus,
        String reason
    ) {
        Order order = getOrderById(orderId);
        Payment payment = getPaymentByOrderId(orderId);
        if (order == null || payment == null) {
            throw new IllegalArgumentException("Order or payment record not found.");
        }
        if (!"ADMIN".equals(callerEmail) && !order.getUserEmail().equalsIgnoreCase(callerEmail)) {
            throw new SecurityException("Not authorized to update payment for this order.");
        }
        String status = "CANCELLED".equalsIgnoreCase(failureStatus) ? "CANCELLED" : "FAILED";
        String note = Validation.isNotBlank(reason) ? reason.trim() : "Online payment was " + status.toLowerCase() + ".";
        String nowTs = LocalDateTime.now().format(TS_FMT);
        payment.setPaymentStatus(status);
        payment.setPaymentNote(note);
        payment.setUpdatedAt(nowTs);
        order.setPaymentStatus(status);
        order.setUpdatedAt(nowTs);

        if (dbManager != null) {
            dbManager.updatePaymentStatus(order.getOrderId(), status, note);
        }
        emailService.sendPaymentStatusNotification(order.getUserEmail(), order.getOrderId(), payment.getPaymentMethod(), status, payment.getAmount());
        return payment;
    }

    // -------------------------------------------------------------------------
    // 19. Customer Feedback & Reviews
    // -------------------------------------------------------------------------

    public synchronized FlowerReview addReview(String userEmail, String flowerRef, int rating, String comment) {
        User customer = userService.getUserByEmail(userEmail);
        if (customer == null) {
            throw new IllegalStateException("Customer account not found.");
        }
        Flower flower = flowerService.findFlower(flowerRef);
        if (flower == null) {
            throw new IllegalArgumentException("Flower not found.");
        }
        if (!SystemValidation.isValidRating(rating)) {
            throw new IllegalArgumentException("Rating must be between 1 and 5 stars.");
        }
        if (!Validation.isNotBlank(comment) || comment.trim().length() < 3) {
            throw new IllegalArgumentException("Review comment must be at least 3 characters.");
        }

        String id = String.format("REV-%04d", reviewCounter.getAndIncrement());
        String nowTs = LocalDateTime.now().format(TS_FMT);
        FlowerReview review = new FlowerReview(
            id,
            flower.getFlowerId(),
            flower.getName(),
            customer.getEmail(),
            customer.getName(),
            rating,
            comment.trim(),
            nowTs
        );
        reviews.add(review);

        syncUserToDb(userEmail);
        if (dbManager != null) {
            dbManager.saveReview(id, flower.getFlowerId(), customer.getEmail(), customer.getName(), rating, review.getComment());
        }
        return review;
    }

    public List<FlowerReview> getReviews(String flowerIdFilter) {
        List<FlowerReview> result = new ArrayList<>();
        String filterId = null;
        if (Validation.isNotBlank(flowerIdFilter)) {
            Flower f = flowerService.findFlower(flowerIdFilter);
            filterId = f != null ? f.getFlowerId() : flowerIdFilter.trim().toUpperCase();
        }
        synchronized (reviews) {
            for (FlowerReview r : reviews) {
                if (filterId == null || r.getFlowerId().equalsIgnoreCase(filterId)) {
                    result.add(r);
                }
            }
        }
        return result;
    }

    public synchronized boolean deleteReview(String reviewId, String callerIdentity) {
        if (!Validation.isNotBlank(reviewId)) {
            throw new IllegalArgumentException("reviewId is required.");
        }
        synchronized (reviews) {
            for (int i = 0; i < reviews.size(); i++) {
                FlowerReview r = reviews.get(i);
                if (r.getReviewId().equalsIgnoreCase(reviewId.trim())) {
                    if (!"ADMIN".equals(callerIdentity) && !r.getUserEmail().equalsIgnoreCase(callerIdentity)) {
                        throw new SecurityException("You can delete only your own reviews.");
                    }
                    reviews.remove(i);
                    if (dbManager != null) {
                        dbManager.deleteReview(r.getReviewId());
                    }
                    return true;
                }
            }
        }
        throw new IllegalArgumentException("Review not found.");
    }

    // -------------------------------------------------------------------------
    // 20. Contact Form Management
    // -------------------------------------------------------------------------

    public synchronized ContactMessage submitContactMessage(String name, String email, String subject, String message) {
        if (!Validation.isValidName(name)) {
            throw new IllegalArgumentException("Name is required and must be at least 2 characters.");
        }
        if (!Validation.isValidEmail(email)) {
            throw new IllegalArgumentException("Please enter a valid email address.");
        }
        if (!Validation.isNotBlank(subject) || subject.trim().length() < 3) {
            throw new IllegalArgumentException("Subject must be at least 3 characters.");
        }
        if (!Validation.isNotBlank(message) || message.trim().length() < 5) {
            throw new IllegalArgumentException("Message must be at least 5 characters.");
        }

        String id = String.format("MSG-%04d", contactCounter.getAndIncrement());
        String nowTs = LocalDateTime.now().format(TS_FMT);
        ContactMessage cm = new ContactMessage(
            id,
            name.trim(),
            email.trim().toLowerCase(),
            subject.trim(),
            message.trim(),
            "NEW",
            nowTs
        );
        contactMessages.put(id, cm);
        if (dbManager != null) {
            dbManager.saveContactMessage(id, cm.getName(), cm.getEmail(), cm.getSubject(), cm.getMessage(), "NEW");
        }
        return cm;
    }

    public List<ContactMessage> getAllContactMessages() {
        synchronized (contactMessages) {
            return new ArrayList<>(contactMessages.values());
        }
    }

    public synchronized ContactMessage updateContactMessageStatus(String messageId, String status) {
        ContactMessage cm = contactMessages.get(messageId.trim().toUpperCase());
        if (cm == null) {
            throw new IllegalArgumentException("Contact message not found.");
        }
        String normalized = status == null ? "" : status.trim().toUpperCase();
        if (!"NEW".equals(normalized) && !"REVIEWED".equals(normalized) && !"RESOLVED".equals(normalized)) {
            throw new IllegalArgumentException("Status must be NEW, REVIEWED, or RESOLVED.");
        }
        cm.setStatus(normalized);
        if (dbManager != null) {
            dbManager.saveContactMessage(cm.getMessageId(), cm.getName(), cm.getEmail(), cm.getSubject(), cm.getMessage(), normalized);
        }
        return cm;
    }

    // -------------------------------------------------------------------------
    // 22. Invoice Generation
    // -------------------------------------------------------------------------

    public Invoice getInvoiceByOrderOrNumber(String orderId, String invoiceNumber) {
        Order order = null;
        if (Validation.isNotBlank(orderId)) {
            order = ordersById.get(orderId.trim().toUpperCase());
        } else if (Validation.isNotBlank(invoiceNumber)) {
            order = ordersByInvoice.get(invoiceNumber.trim().toUpperCase());
        }
        return order == null ? null : new Invoice(order);
    }

    // -------------------------------------------------------------------------
    // 23 & 24. Sales Reports & Admin Dashboard
    // -------------------------------------------------------------------------

    public Map<String, Object> buildSalesReport(String type, LocalDate dateFilter, YearMonth monthFilter) {
        String reportType = Validation.isNotBlank(type) ? type.trim().toLowerCase() : "all";
        LocalDate targetDate = dateFilter == null ? LocalDate.now() : dateFilter;
        YearMonth targetMonth = monthFilter == null ? YearMonth.now() : monthFilter;

        int totalOrders = 0;
        int cancelledOrders = 0;
        double totalRevenue = 0.0;
        Map<String, Integer> qtyByFlower = new LinkedHashMap<>();
        Map<String, Double> revByFlower = new LinkedHashMap<>();
        Map<String, String> nameByFlower = new LinkedHashMap<>();

        synchronized (ordersById) {
            for (Order order : ordersById.values()) {
                boolean include = true;
                if ("daily".equals(reportType)) {
                    include = targetDate.equals(order.getOrderDate());
                } else if ("monthly".equals(reportType)) {
                    include = YearMonth.from(order.getOrderDate()).equals(targetMonth);
                }
                if (!include) continue;

                totalOrders++;
                if ("CANCELLED".equalsIgnoreCase(order.getStatus())) {
                    cancelledOrders++;
                    continue;
                }
                totalRevenue += order.getTotalAmount();
                for (OrderItem oi : order.getItems()) {
                    qtyByFlower.merge(oi.getFlowerId(), oi.getQuantity(), Integer::sum);
                    revByFlower.merge(oi.getFlowerId(), oi.getLineTotal(), Double::sum);
                    nameByFlower.put(oi.getFlowerId(), oi.getFlowerName());
                }
            }
        }

        List<Map<String, Object>> bestSelling = new ArrayList<>();
        List<String> flowerIds = new ArrayList<>(qtyByFlower.keySet());
        flowerIds.sort((a, b) -> Integer.compare(qtyByFlower.get(b), qtyByFlower.get(a)));
        for (String fId : flowerIds) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("flowerId", fId);
            row.put("flowerName", nameByFlower.get(fId));
            row.put("unitsSold", qtyByFlower.get(fId));
            row.put("revenue", revByFlower.get(fId));
            bestSelling.add(row);
        }

        Map<String, Object> report = new LinkedHashMap<>();
        report.put("reportType", reportType);
        report.put("date", targetDate.toString());
        report.put("month", targetMonth.toString());
        report.put("totalOrders", totalOrders);
        report.put("activeOrders", totalOrders - cancelledOrders);
        report.put("cancelledOrders", cancelledOrders);
        report.put("totalRevenue", totalRevenue);
        report.put("bestSellingFlowers", bestSelling);
        return report;
    }

    public List<Flower> getLowStockFlowers(int threshold) {
        List<Flower> low = new ArrayList<>();
        for (Flower f : flowerService.getAllFlowers(null)) {
            if (f.getStockQuantity() <= threshold) {
                low.add(f);
            }
        }
        return low;
    }

    public List<Order> getRecentOrders(int limit) {
        List<Order> all;
        synchronized (ordersById) {
            all = new ArrayList<>(ordersById.values());
        }
        Collections.reverse(all);
        if (all.size() > limit) {
            return all.subList(0, limit);
        }
        return all;
    }

    public double calculateTotalSales() {
        double sum = 0.0;
        synchronized (ordersById) {
            for (Order order : ordersById.values()) {
                if (!"CANCELLED".equalsIgnoreCase(order.getStatus())) {
                    sum += order.getTotalAmount();
                }
            }
        }
        return sum;
    }

    public int getTotalOrdersCount() {
        return ordersById.size();
    }

    public int getTotalCustomersCount() {
        int dbCount = dbManager != null ? dbManager.countUsers() : -1;
        return Math.max(userService.getUserCount(), dbCount);
    }

    public List<FlowerCategory> getAllCategories() {
        return flowerService.getAllCategories();
    }

    public List<Flower> getAllFlowers() {
        return flowerService.getAllFlowers(null);
    }

    public List<User> getRegisteredCustomers() {
        return userService.getAllUsers();
    }
}
