package service;

import database.DatabaseManager;
import flower.Flower;
import flower.FlowerCategory;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import util.FlowerValidation;
import util.Validation;

/**
 * In-memory service managing Flower Mart flowers, categories, INR pricing, and stock.
 * Uses Java Collections until MySQL/JDBC is connected in a later phase.
 */
public class FlowerService {

    private final Map<String, FlowerCategory> categoriesById = Collections.synchronizedMap(new LinkedHashMap<>());
    private final Map<String, Flower> flowersById = Collections.synchronizedMap(new LinkedHashMap<>());
    private final AtomicInteger categoryCounter = new AtomicInteger(1);
    private final AtomicInteger flowerCounter = new AtomicInteger(1);
    private DatabaseManager dbManager;

    public FlowerService() {
        seedInitialData();
    }

    /** Attach JDBC DatabaseManager to synchronize flower, category, price, and stock writes to MySQL. */
    public void setDatabaseManager(DatabaseManager dbManager) {
        this.dbManager = dbManager;
    }

    /** Load persisted categories, flowers, and stock from MySQL so restarts retain changes. */
    public synchronized void hydrateFromDatabase() {
        if (dbManager == null || !dbManager.isDbAvailable()) {
            return;
        }
        List<Map<String, Object>> catRows = dbManager.loadAllCategories();
        List<Map<String, Object>> flwRows = dbManager.loadAllFlowers();
        if (catRows.isEmpty() && flwRows.isEmpty()) {
            return;
        }

        categoriesById.clear();
        flowersById.clear();
        int maxCat = 0;
        for (Map<String, Object> c : catRows) {
            String cid = (String) c.get("categoryId");
            categoriesById.put(cid, new FlowerCategory(cid, (String) c.get("name"), (String) c.get("description")));
            maxCat = Math.max(maxCat, extractTrailingNumber(cid));
        }
        if (maxCat > 0) categoryCounter.set(maxCat + 1);

        int maxFlw = 0;
        for (Map<String, Object> f : flwRows) {
            String fid = (String) f.get("flowerId");
            flowersById.put(fid, new Flower(
                fid,
                (String) f.get("name"),
                (String) f.get("description"),
                (String) f.get("imagePath"),
                (String) f.get("categoryId"),
                (String) f.get("categoryName"),
                (Double) f.get("price"),
                (Integer) f.get("stockQuantity")
            ));
            maxFlw = Math.max(maxFlw, extractTrailingNumber(fid));
        }
        if (maxFlw > 0) flowerCounter.set(maxFlw + 1);
    }

    private int extractTrailingNumber(String id) {
        if (id == null) return 0;
        int dash = id.lastIndexOf('-');
        if (dash < 0 || dash + 1 >= id.length()) return 0;
        try {
            return Integer.parseInt(id.substring(dash + 1));
        } catch (NumberFormatException ex) {
            return 0;
        }
    }

    private void syncFlowerToDb(Flower flower) {
        if (dbManager != null && dbManager.isDbAvailable() && flower != null) {
            dbManager.saveFlowerAndStock(
                flower.getFlowerId(),
                flower.getName(),
                flower.getDescription(),
                flower.getImagePath(),
                flower.getCategoryId(),
                flower.getPrice(),
                flower.getStockQuantity()
            );
        }
    }

    /** Populate initial Flower Mart categories and flowers in memory. */
    private void seedInitialData() {
        FlowerCategory roses = createCategoryRecord("Roses", "Classic long-stemmed roses for love and gifting");
        FlowerCategory sacred = createCategoryRecord("Sacred & Traditional", "Fresh blooms for puja, rituals, and festivals");
        FlowerCategory fragrant = createCategoryRecord("Fragrant Blooms", "Aromatic white blossoms for garlands and decor");
        FlowerCategory garden = createCategoryRecord("Garden & Ornamental", "Vibrant seasonal blooms for bright arrangements");

        createFlowerRecord("Red Rose", "Velvety crimson fresh red rose stem.", "assets/flowers/red-rose.jpg", roses, 25, 50);
        createFlowerRecord("Lotus", "Fresh pink Indian lotus bloom.", "assets/flowers/lotus.jpg", sacred, 20, 30);
        createFlowerRecord("Marigold", "Bright golden-orange genda bloom for festive decor.", "assets/flowers/marigold.jpg", sacred, 5, 120);
        createFlowerRecord("Mogra", "Fragrant white Arabian jasmine blossoms.", "assets/flowers/mogra.jpg", fragrant, 10, 100);
        createFlowerRecord("Kaner", "Vibrant ornamental pink oleander bloom.", "assets/flowers/kaner.jpg", garden, 15, 45);
        createFlowerRecord("Yellow Rose", "Cheerful bright yellow rose stem for friendship.", "assets/flowers/yellow-rose.jpg", roses, 25, 40);
        createFlowerRecord("Gerbera", "Crisp, colorful gerbera daisy bloom.", "assets/flowers/gerbera.jpg", garden, 15, 60);
        createFlowerRecord("Hibiscus", "Fresh vibrant hibiscus flower.", "assets/flowers/hibiscus.jpg", sacred, 10, 35);
        createFlowerRecord("Jasmine", "Delicate aromatic jasmine flower.", "assets/flowers/jasmine.jpg", fragrant, 5, 80);
        createFlowerRecord("Sunflower", "Radiant golden sunflower stem.", "assets/flowers/sunflower.jpg", garden, 30, 25);
    }

    private FlowerCategory createCategoryRecord(String name, String description) {
        String id = String.format("CAT-%03d", categoryCounter.getAndIncrement());
        FlowerCategory category = new FlowerCategory(id, name, description);
        categoriesById.put(id, category);
        return category;
    }

    private Flower createFlowerRecord(
        String name,
        String description,
        String imagePath,
        FlowerCategory category,
        double price,
        int stockQuantity
    ) {
        String id = String.format("FLW-%03d", flowerCounter.getAndIncrement());
        String catId = category == null ? "" : category.getCategoryId();
        String catName = category == null ? "Uncategorized" : category.getName();
        Flower flower = new Flower(id, name, description, imagePath, catId, catName, price, stockQuantity);
        flowersById.put(id, flower);
        return flower;
    }

    // -------------------------------------------------------------------------
    // Category Management (Functionality 6)
    // -------------------------------------------------------------------------

    /** Return all flower categories in insertion order. */
    public List<FlowerCategory> getAllCategories() {
        synchronized (categoriesById) {
            return new ArrayList<>(categoriesById.values());
        }
    }

    /** Look up a category by ID or case-insensitive name. */
    public FlowerCategory findCategory(String idOrName) {
        if (!Validation.isNotBlank(idOrName)) {
            return null;
        }
        String key = idOrName.trim();
        synchronized (categoriesById) {
            FlowerCategory byId = categoriesById.get(key.toUpperCase());
            if (byId != null) {
                return byId;
            }
            for (FlowerCategory category : categoriesById.values()) {
                if (category.getCategoryId().equalsIgnoreCase(key) || category.getName().equalsIgnoreCase(key)) {
                    return category;
                }
            }
            return null;
        }
    }

    /** Count how many flowers are assigned to the given category ID. */
    public int countFlowersInCategory(String categoryId) {
        int count = 0;
        synchronized (flowersById) {
            for (Flower flower : flowersById.values()) {
                if (categoryId.equals(flower.getCategoryId())) {
                    count++;
                }
            }
        }
        return count;
    }

    /** Add a new flower category with validation and duplicate check. */
    public synchronized FlowerCategory addCategory(String name, String description) {
        if (!FlowerValidation.isValidCategoryName(name)) {
            throw new IllegalArgumentException("Category name must be at least 2 characters.");
        }
        String cleanName = name.trim();
        if (findCategory(cleanName) != null) {
            throw new IllegalArgumentException("A category with this name already exists.");
        }
        String cleanDesc = description == null ? "" : description.trim();
        FlowerCategory created = createCategoryRecord(cleanName, cleanDesc);
        if (dbManager != null && dbManager.isDbAvailable()) {
            dbManager.saveCategory(created.getCategoryId(), created.getName(), created.getDescription());
        }
        return created;
    }

    /** Edit an existing category's name (and optional description) and sync assigned flowers. */
    public synchronized FlowerCategory editCategory(String categoryId, String newName, String newDescription) {
        FlowerCategory category = findCategory(categoryId);
        if (category == null) {
            throw new IllegalArgumentException("Category not found.");
        }
        if (newName != null) {
            if (!FlowerValidation.isValidCategoryName(newName)) {
                throw new IllegalArgumentException("Category name must be at least 2 characters.");
            }
            String cleanName = newName.trim();
            FlowerCategory existing = findCategory(cleanName);
            if (existing != null && !existing.getCategoryId().equals(category.getCategoryId())) {
                throw new IllegalArgumentException("Another category already uses this name.");
            }
            category.setName(cleanName);

            // Keep categoryName synchronized on all flowers assigned to this category
            synchronized (flowersById) {
                for (Flower flower : flowersById.values()) {
                    if (category.getCategoryId().equals(flower.getCategoryId())) {
                        flower.setCategoryName(cleanName);
                    }
                }
            }
        }
        if (newDescription != null) {
            category.setDescription(newDescription.trim());
        }
        if (dbManager != null && dbManager.isDbAvailable()) {
            dbManager.saveCategory(category.getCategoryId(), category.getName(), category.getDescription());
        }
        return category;
    }

    /** Delete a category and mark previously assigned flowers as Uncategorized. */
    public synchronized int deleteCategory(String categoryId) {
        FlowerCategory category = findCategory(categoryId);
        if (category == null) {
            throw new IllegalArgumentException("Category not found.");
        }
        categoriesById.remove(category.getCategoryId());
        if (dbManager != null && dbManager.isDbAvailable()) {
            dbManager.deleteCategory(category.getCategoryId());
        }
        int unassignedCount = 0;
        synchronized (flowersById) {
            for (Flower flower : flowersById.values()) {
                if (category.getCategoryId().equals(flower.getCategoryId())) {
                    flower.setCategoryId("");
                    flower.setCategoryName("Uncategorized");
                    unassignedCount++;
                }
            }
        }
        return unassignedCount;
    }

    // -------------------------------------------------------------------------
    // Flower Management (Functionality 5)
    // -------------------------------------------------------------------------

    /** Return all flowers, optionally filtered by category ID or category name. */
    public List<Flower> getAllFlowers(String categoryFilter) {
        List<Flower> result = new ArrayList<>();
        synchronized (flowersById) {
            if (!Validation.isNotBlank(categoryFilter)) {
                result.addAll(flowersById.values());
                return result;
            }
            String filter = categoryFilter.trim();
            for (Flower flower : flowersById.values()) {
                if (flower.getCategoryId().equalsIgnoreCase(filter)
                    || flower.getCategoryName().equalsIgnoreCase(filter)) {
                    result.add(flower);
                }
            }
        }
        return result;
    }

    /** Find a flower by ID or case-insensitive name. */
    public Flower findFlower(String idOrName) {
        if (!Validation.isNotBlank(idOrName)) {
            return null;
        }
        String key = idOrName.trim();
        synchronized (flowersById) {
            Flower byId = flowersById.get(key.toUpperCase());
            if (byId != null) {
                return byId;
            }
            for (Flower flower : flowersById.values()) {
                if (flower.getFlowerId().equalsIgnoreCase(key) || flower.getName().equalsIgnoreCase(key)) {
                    return flower;
                }
            }
            return null;
        }
    }

    /** Add a new flower product after validating name, description, image path, category, price, and stock. */
    public synchronized Flower addFlower(
        String name,
        String description,
        String imagePath,
        String categoryRef,
        double price,
        int stockQuantity
    ) {
        if (!FlowerValidation.isValidFlowerName(name)) {
            throw new IllegalArgumentException("Flower name must be at least 2 characters.");
        }
        if (!FlowerValidation.isValidDescription(description)) {
            throw new IllegalArgumentException("Flower description must be at least 3 characters.");
        }
        if (!FlowerValidation.isValidImagePath(imagePath)) {
            throw new IllegalArgumentException("A valid flower image path is required.");
        }
        if (!FlowerValidation.isValidPrice(price)) {
            throw new IllegalArgumentException("Flower price must be greater than 0.");
        }
        if (!FlowerValidation.isValidStockQuantity(stockQuantity)) {
            throw new IllegalArgumentException("Stock quantity cannot be negative.");
        }

        String cleanName = name.trim();
        if (findFlower(cleanName) != null) {
            throw new IllegalArgumentException("A flower with this name already exists.");
        }

        FlowerCategory category = null;
        if (Validation.isNotBlank(categoryRef)) {
            category = findCategory(categoryRef);
            if (category == null) {
                throw new IllegalArgumentException("Selected flower category does not exist.");
            }
        }

        Flower created = createFlowerRecord(
            cleanName,
            description.trim(),
            imagePath.trim(),
            category,
            price,
            stockQuantity
        );
        syncFlowerToDb(created);
        return created;
    }

    /** Edit an existing flower's name, description, image path, or assigned category. */
    public synchronized Flower editFlower(
        String flowerId,
        String newName,
        String newDescription,
        String newImagePath,
        String newCategoryRef
    ) {
        Flower flower = findFlower(flowerId);
        if (flower == null) {
            throw new IllegalArgumentException("Flower not found.");
        }

        if (newName != null) {
            if (!FlowerValidation.isValidFlowerName(newName)) {
                throw new IllegalArgumentException("Flower name must be at least 2 characters.");
            }
            String cleanName = newName.trim();
            Flower existing = findFlower(cleanName);
            if (existing != null && !existing.getFlowerId().equals(flower.getFlowerId())) {
                throw new IllegalArgumentException("Another flower already uses this name.");
            }
            flower.setName(cleanName);
        }

        if (newDescription != null) {
            if (!FlowerValidation.isValidDescription(newDescription)) {
                throw new IllegalArgumentException("Flower description must be at least 3 characters.");
            }
            flower.setDescription(newDescription.trim());
        }

        if (newImagePath != null) {
            if (!FlowerValidation.isValidImagePath(newImagePath)) {
                throw new IllegalArgumentException("A valid flower image path is required.");
            }
            flower.setImagePath(newImagePath.trim());
        }

        if (newCategoryRef != null) {
            if (newCategoryRef.trim().isEmpty()) {
                flower.setCategoryId("");
                flower.setCategoryName("Uncategorized");
            } else {
                FlowerCategory category = findCategory(newCategoryRef);
                if (category == null) {
                    throw new IllegalArgumentException("Selected flower category does not exist.");
                }
                flower.setCategoryId(category.getCategoryId());
                flower.setCategoryName(category.getName());
            }
        }

        syncFlowerToDb(flower);
        return flower;
    }

    /** Assign an existing flower to an existing category. */
    public synchronized Flower assignFlowerToCategory(String flowerId, String categoryRef) {
        Flower flower = findFlower(flowerId);
        if (flower == null) {
            throw new IllegalArgumentException("Flower not found.");
        }
        FlowerCategory category = findCategory(categoryRef);
        if (category == null) {
            throw new IllegalArgumentException("Category not found.");
        }
        flower.setCategoryId(category.getCategoryId());
        flower.setCategoryName(category.getName());
        syncFlowerToDb(flower);
        return flower;
    }

    /** Delete a flower by ID. */
    public synchronized Flower deleteFlower(String flowerId) {
        Flower flower = findFlower(flowerId);
        if (flower == null) {
            throw new IllegalArgumentException("Flower not found.");
        }
        flowersById.remove(flower.getFlowerId());
        if (dbManager != null && dbManager.isDbAvailable()) {
            dbManager.deleteFlower(flower.getFlowerId());
        }
        return flower;
    }

    // -------------------------------------------------------------------------
    // Flower Price Management (Functionality 7)
    // -------------------------------------------------------------------------

    /** Update the individual INR price of a flower. */
    public synchronized Flower updateFlowerPrice(String flowerId, double newPrice) {
        Flower flower = findFlower(flowerId);
        if (flower == null) {
            throw new IllegalArgumentException("Flower not found.");
        }
        if (!FlowerValidation.isValidPrice(newPrice)) {
            throw new IllegalArgumentException("Price must be greater than 0.");
        }
        flower.setPrice(newPrice);
        syncFlowerToDb(flower);
        return flower;
    }

    /** Calculate total price in INR for the specified flower and quantity. */
    public double calculateTotalPrice(String flowerId, int quantity) {
        Flower flower = findFlower(flowerId);
        if (flower == null) {
            throw new IllegalArgumentException("Flower not found.");
        }
        if (quantity <= 0) {
            throw new IllegalArgumentException("Quantity must be at least 1.");
        }
        return flower.getPrice() * quantity;
    }

    // -------------------------------------------------------------------------
    // Flower Stock Management (Functionality 8)
    // -------------------------------------------------------------------------

    /** Add stock quantity to an existing flower. */
    public synchronized Flower addStock(String flowerId, int addedQuantity) {
        Flower flower = findFlower(flowerId);
        if (flower == null) {
            throw new IllegalArgumentException("Flower not found.");
        }
        if (addedQuantity <= 0) {
            throw new IllegalArgumentException("Added stock quantity must be at least 1.");
        }
        flower.setStockQuantity(flower.getStockQuantity() + addedQuantity);
        syncFlowerToDb(flower);
        return flower;
    }

    /** Set exact available stock quantity for a flower (0 sets status to Out of Stock). */
    public synchronized Flower updateStock(String flowerId, int newQuantity) {
        Flower flower = findFlower(flowerId);
        if (flower == null) {
            throw new IllegalArgumentException("Flower not found.");
        }
        if (!FlowerValidation.isValidStockQuantity(newQuantity)) {
            throw new IllegalArgumentException("Stock quantity cannot be negative.");
        }
        flower.setStockQuantity(newQuantity);
        syncFlowerToDb(flower);
        return flower;
    }

    /**
     * Reduce stock when flowers are ordered (ready for future Order module integration).
     * Automatically transitions status to "Out of Stock" if remaining quantity reaches 0.
     */
    public synchronized Flower reduceStock(String flowerId, int orderQuantity) {
        Flower flower = findFlower(flowerId);
        if (flower == null) {
            throw new IllegalArgumentException("Flower not found.");
        }
        if (orderQuantity <= 0) {
            throw new IllegalArgumentException("Order quantity must be at least 1.");
        }
        if (flower.getStockQuantity() <= 0) {
            throw new IllegalArgumentException(flower.getName() + " is currently Out of Stock.");
        }
        if (orderQuantity > flower.getStockQuantity()) {
            throw new IllegalArgumentException(
                "Insufficient stock for " + flower.getName() + ". Available: " + flower.getStockQuantity()
            );
        }
        flower.setStockQuantity(flower.getStockQuantity() - orderQuantity);
        syncFlowerToDb(flower);
        return flower;
    }
}
