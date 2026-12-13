package com.campusmate.web;

import com.campusmate.model.User;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Keeps track of logged-in sessions. The browser only receives a random,
 * HttpOnly cookie; it can never read or forge the session.
 * Sessions are intentionally not persisted: after a restart users log in again.
 */
public class SessionManager {

    public static final String COOKIE = "CAMPUSMATE_SESSION";
    private static final long IDLE_TIMEOUT_MS = 2 * 60 * 60 * 1000L;

    private final Map<String, Session> sessions = new ConcurrentHashMap<>();
    private final SecureRandom random = new SecureRandom();

    public Session create(User user) {
        Session s = new Session(randomToken(), user.getId(), user.getRole(), randomToken());
        sessions.put(s.getToken(), s);
        return s;
    }

    public Session find(String token) {
        if (token == null) return null;
        Session s = sessions.get(token);
        if (s == null) return null;
        if (System.currentTimeMillis() - s.getLastAccess() > IDLE_TIMEOUT_MS) {
            sessions.remove(token);
            return null;
        }
        s.touch();
        return s;
    }

    public void destroy(String token) { if (token != null) sessions.remove(token); }

    public void destroyAllFor(String userId) { sessions.values().removeIf(s -> s.getUserId().equals(userId)); }

    private String randomToken() {
        byte[] b = new byte[32];
        random.nextBytes(b);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(b);
    }
}
