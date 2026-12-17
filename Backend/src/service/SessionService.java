package service;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Manages separate in-memory sessions for normal users and administrators.
 */
public class SessionService {

    // Separate token stores ensure normal user tokens can never access admin routes
    private final Map<String, String> userSessions = new ConcurrentHashMap<>();
    private final Map<String, String> adminSessions = new ConcurrentHashMap<>();

    /** Create a new login session for a customer and return its token. */
    public String createUserSession(String userEmail) {
        String token = "USR-" + UUID.randomUUID().toString();
        userSessions.put(token, userEmail.toLowerCase());
        return token;
    }

    /** Return the logged-in user's email for a valid user token, or null. */
    public String getLoggedInUserEmail(String token) {
        if (token == null || token.trim().isEmpty()) {
            return null;
        }
        return userSessions.get(token.trim());
    }

    /** Update stored email across active sessions when a user updates their email. */
    public void updateUserSessionEmail(String oldEmail, String newEmail) {
        if (oldEmail == null || newEmail == null) return;
        String oldKey = oldEmail.toLowerCase();
        String newKey = newEmail.toLowerCase();
        for (Map.Entry<String, String> entry : userSessions.entrySet()) {
            if (oldKey.equals(entry.getValue())) {
                entry.setValue(newKey);
            }
        }
    }

    /** End a customer's session on logout. */
    public boolean invalidateUserSession(String token) {
        if (token == null) return false;
        return userSessions.remove(token.trim()) != null;
    }

    /** Check whether a token belongs to a normal customer session. */
    public boolean isUserSession(String token) {
        return token != null && userSessions.containsKey(token.trim());
    }

    /** Create a separate session for the administrator. */
    public String createAdminSession(String adminEmail) {
        String token = "ADM-" + UUID.randomUUID().toString();
        adminSessions.put(token, adminEmail.toLowerCase());
        return token;
    }

    /** Return the admin email if the token is a valid admin session, or null. */
    public String getLoggedInAdminEmail(String token) {
        if (token == null || token.trim().isEmpty()) {
            return null;
        }
        return adminSessions.get(token.trim());
    }

    /** End an administrator's session on logout. */
    public boolean invalidateAdminSession(String token) {
        if (token == null) return false;
        return adminSessions.remove(token.trim()) != null;
    }
}
