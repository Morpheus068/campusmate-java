package com.campusmate.web;

import com.campusmate.model.enums.Role;

/** A logged-in browser session. */
public class Session {
    private final String token;
    private final String userId;
    private final Role role;
    private final String csrfToken;
    private volatile long lastAccess;

    public Session(String token, String userId, Role role, String csrfToken) {
        this.token = token;
        this.userId = userId;
        this.role = role;
        this.csrfToken = csrfToken;
        this.lastAccess = System.currentTimeMillis();
    }

    public void touch() { lastAccess = System.currentTimeMillis(); }

    public String getToken() { return token; }
    public String getUserId() { return userId; }
    public Role getRole() { return role; }
    public String getCsrfToken() { return csrfToken; }
    public long getLastAccess() { return lastAccess; }
}
