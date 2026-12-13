package com.campusmate.model;

import com.campusmate.json.JsonObject;
import com.campusmate.model.enums.Role;
import java.time.LocalDateTime;

/**
 * Abstract parent of Student, Teacher and Admin (inheritance + polymorphism).
 *
 * Every user can log in; what differs per role is expressed through the
 * abstract methods getRole(), getCode() and getDisplayTitle(), which each
 * subclass overrides in its own way.
 */
public abstract class User extends BaseEntity {

    private String username;
    private String passwordHash;
    private String fullName;
    private String email;
    private String phone;
    private boolean active = true;
    private LocalDateTime lastLoginAt;

    public abstract Role getRole();

    /** Institutional code: student ID, employee ID or admin code. */
    public abstract String getCode();

    /** A short human description shown under the name in the UI. */
    public abstract String getDisplayTitle();

    /** Hook for subclasses to write role-specific fields. */
    protected abstract void writeProfile(JsonObject o);

    /** Hook for subclasses to read role-specific fields. */
    protected abstract void readProfile(JsonObject o);

    @Override
    public String idPrefix() { return "USR"; }

    @Override
    protected final void writeFields(JsonObject o) {
        o.put("role", getRole());
        o.put("username", username);
        o.put("passwordHash", passwordHash);
        o.put("fullName", fullName);
        o.put("email", email);
        o.put("phone", phone);
        o.put("active", active);
        o.put("lastLoginAt", lastLoginAt);
        writeProfile(o);
    }

    @Override
    protected final void readFields(JsonObject o) {
        username = o.getString("username");
        passwordHash = o.getString("passwordHash");
        fullName = o.getString("fullName");
        email = o.getString("email");
        phone = o.getString("phone");
        active = o.getBoolean("active", true);
        lastLoginAt = o.getDateTime("lastLoginAt");
        readProfile(o);
    }

    /** Never send the password hash to the browser. */
    @Override
    public JsonObject toApiJson() {
        JsonObject o = super.toApiJson();
        o.remove("passwordHash");
        o.put("code", getCode());
        o.put("displayTitle", getDisplayTitle());
        o.put("roleLabel", getRole().getLabel());
        return o;
    }

    public String getInitials() {
        if (fullName == null || fullName.isBlank()) return "?";
        String[] parts = fullName.trim().split("\\s+");
        String first = parts[0].substring(0, 1);
        String last = parts.length > 1 ? parts[parts.length - 1].substring(0, 1) : "";
        return (first + last).toUpperCase();
    }

    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }
    public String getPasswordHash() { return passwordHash; }
    public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }
    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
    public LocalDateTime getLastLoginAt() { return lastLoginAt; }
    public void setLastLoginAt(LocalDateTime lastLoginAt) { this.lastLoginAt = lastLoginAt; }
}
