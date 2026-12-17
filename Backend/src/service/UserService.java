package service;

import database.DatabaseManager;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import user.User;
import util.Validation;

/**
 * Handles in-memory user registration, credential verification, profile updates,
 * and optional MySQL JDBC persistence synchronization.
 */
public class UserService {

    private final Map<String, User> usersByEmail = new ConcurrentHashMap<>();
    private final AtomicInteger nextUserId = new AtomicInteger(1);
    private final SessionService sessionService;
    private DatabaseManager dbManager;

    public UserService(SessionService sessionService) {
        this.sessionService = sessionService;
    }

    /** Attach JDBC DatabaseManager so registered and updated users persist in MySQL. */
    public void setDatabaseManager(DatabaseManager dbManager) {
        this.dbManager = dbManager;
    }

    /** Return total count of registered in-memory users. */
    public int getUserCount() {
        return usersByEmail.size();
    }

    /** Return all registered customers (safe User models containing only passwordHash). */
    public List<User> getAllUsers() {
        return new ArrayList<>(usersByEmail.values());
    }

    /** Load persisted customers from MySQL into runtime cache on startup. */
    public void hydrateFromDatabase() {
        if (dbManager == null || !dbManager.isDbAvailable()) {
            return;
        }
        int maxId = 0;
        for (Map<String, Object> row : dbManager.loadAllUsers()) {
            int uid = (Integer) row.get("userId");
            String name = (String) row.get("name");
            String email = ((String) row.get("email")).toLowerCase();
            String phone = (String) row.get("phone");
            String passwordHash = (String) row.get("passwordHash");
            usersByEmail.put(email, new User(uid, name, email, phone, passwordHash));
            if (uid > maxId) {
                maxId = uid;
            }
        }
        if (maxId > 0) {
            nextUserId.set(maxId + 1);
        }
    }

    /**
     * Validate and register a new customer in memory.
     */
    public User registerUser(String name, String email, String phone, String password) {
        if (!Validation.isValidName(name)) {
            throw new IllegalArgumentException("Name is required and must be at least 2 characters.");
        }
        if (!Validation.isValidEmail(email)) {
            throw new IllegalArgumentException("Please enter a valid email address.");
        }
        if (!Validation.isValidPhone(phone)) {
            throw new IllegalArgumentException("Please enter a valid 10-digit Indian phone number.");
        }
        if (!Validation.isValidPassword(password)) {
            throw new IllegalArgumentException("Password must be at least 6 characters long.");
        }

        String normalizedEmail = email.trim().toLowerCase();
        if ("admin@flowermart.in".equals(normalizedEmail)) {
            throw new IllegalArgumentException("This email is reserved for system administration.");
        }
        if (usersByEmail.containsKey(normalizedEmail)) {
            throw new IllegalArgumentException("An account with this email is already registered.");
        }

        String normalizedPhone = Validation.normalizePhone(phone);
        String passwordHash = Validation.hashPassword(password);
        User newUser = new User(
            nextUserId.getAndIncrement(),
            name.trim(),
            normalizedEmail,
            normalizedPhone,
            passwordHash
        );

        usersByEmail.put(normalizedEmail, newUser);
        if (dbManager != null && dbManager.isDbAvailable()) {
            Integer dbUserId = dbManager.upsertUser(newUser.getName(), newUser.getEmail(), newUser.getPhone(), passwordHash);
            if (dbUserId != null) {
                newUser.setUserId(dbUserId);
            }
        }
        return newUser;
    }

    /**
     * Authenticate an existing customer using email and password.
     */
    public User loginUser(String email, String password) {
        if (!Validation.isValidEmail(email)) {
            throw new IllegalArgumentException("Please enter a valid email address.");
        }
        if (!Validation.isNotBlank(password)) {
            throw new IllegalArgumentException("Password is required.");
        }

        String normalizedEmail = email.trim().toLowerCase();
        User user = usersByEmail.get(normalizedEmail);
        if (user == null || !Validation.verifyPasswordHash(password, user.getPasswordHash())) {
            throw new IllegalArgumentException("Invalid email or password.");
        }
        // Automatically migrate legacy salted SHA-256 hash to PBKDF2-HMAC-SHA256 on successful login
        if (Validation.needsPasswordRehash(user.getPasswordHash())) {
            String upgradedHash = Validation.hashPassword(password);
            user.setPasswordHash(upgradedHash);
            if (dbManager != null && dbManager.isDbAvailable()) {
                dbManager.updateUserPasswordHash(normalizedEmail, upgradedHash);
            }
        }
        return user;
    }

    /**
     * Retrieve a registered user by email.
     */
    public User getUserByEmail(String email) {
        if (email == null) return null;
        return usersByEmail.get(email.trim().toLowerCase());
    }

    /**
     * Validate and update the logged-in user's name, email, and phone number.
     */
    public User updateUserProfile(String currentEmail, String newName, String newEmail, String newPhone) {
        if (currentEmail == null) {
            throw new IllegalStateException("User session is invalid.");
        }

        String oldKey = currentEmail.trim().toLowerCase();
        User user = usersByEmail.get(oldKey);
        if (user == null) {
            throw new IllegalStateException("User record not found.");
        }

        if (!Validation.isValidName(newName)) {
            throw new IllegalArgumentException("Updated name must be at least 2 characters.");
        }
        if (!Validation.isValidEmail(newEmail)) {
            throw new IllegalArgumentException("Updated email address is invalid.");
        }
        if (!Validation.isValidPhone(newPhone)) {
            throw new IllegalArgumentException("Updated phone number must be a valid 10-digit Indian number.");
        }

        String newKey = newEmail.trim().toLowerCase();
        if ("admin@flowermart.in".equals(newKey)) {
            throw new IllegalArgumentException("This email is reserved for system administration.");
        }
        if (!newKey.equals(oldKey) && usersByEmail.containsKey(newKey)) {
            throw new IllegalArgumentException("Another account already uses that email address.");
        }

        user.setName(newName.trim());
        user.setEmail(newKey);
        user.setPhone(Validation.normalizePhone(newPhone));

        // Re-key in-memory store and update active sessions if email changed
        if (!newKey.equals(oldKey)) {
            usersByEmail.remove(oldKey);
            usersByEmail.put(newKey, user);
            sessionService.updateUserSessionEmail(oldKey, newKey);
        }
        if (dbManager != null && dbManager.isDbAvailable()) {
            dbManager.updateUserProfile(oldKey, user.getName(), user.getEmail(), user.getPhone());
        }

        return user;
    }
}
