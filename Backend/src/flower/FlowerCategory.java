package flower;

import util.Validation;

/**
 * Represents a flower category in Flower Mart.
 */
public class FlowerCategory {

    private String categoryId;
    private String name;
    private String description;

    public FlowerCategory(String categoryId, String name, String description) {
        this.categoryId = categoryId;
        this.name = name;
        this.description = description == null ? "" : description;
    }

    public String getCategoryId() {
        return categoryId;
    }

    public void setCategoryId(String categoryId) {
        this.categoryId = categoryId;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description == null ? "" : description;
    }

    /** Convert category details into a JSON object string. */
    public String toJson(int flowerCount) {
        return "{"
            + "\"categoryId\":\"" + Validation.escapeJson(categoryId) + "\","
            + "\"name\":\"" + Validation.escapeJson(name) + "\","
            + "\"description\":\"" + Validation.escapeJson(description) + "\","
            + "\"flowerCount\":" + flowerCount
            + "}";
    }
}
