package user;

import util.Validation;

/**
 * Model class representing a registered Flower Mart customer.
 * Stores only salted password hashes (never plain-text passwords).
 */
public class User {

    private int userId;
    private String name;
    private String email;
    private String phone;
    private String passwordHash;
    private final String role;

    public User(int userId, String name, String email, String phone, String passwordHash) {
        this.userId = userId;
        this.name = name;
        this.email = email;
        this.phone = phone;
        this.passwordHash = passwordHash;
        this.role = "USER";
    }

    public int getUserId() {
        return userId;
    }

    public void setUserId(int userId) {
        this.userId = userId;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public void setPasswordHash(String passwordHash) {
        this.passwordHash = passwordHash;
    }

    public String getRole() {
        return role;
    }

    /** Convert user profile details to JSON without exposing the password. */
    public String toJson() {
        return "{"
            + "\"userId\":" + userId + ","
            + "\"name\":\"" + Validation.escapeJson(name) + "\","
            + "\"email\":\"" + Validation.escapeJson(email) + "\","
            + "\"phone\":\"" + Validation.escapeJson(phone) + "\","
            + "\"role\":\"" + Validation.escapeJson(role) + "\""
            + "}";
    }
}
