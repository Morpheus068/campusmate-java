package com.campusmate.model;

import com.campusmate.json.JsonObject;
import com.campusmate.model.enums.NotificationType;

/** An in-app notification for one user. */
public class Notification extends BaseEntity {
    private String userId;
    private NotificationType type = NotificationType.SYSTEM;
    private String title;
    private String message;
    private String link;
    private boolean read;
    private String dedupeKey;

    @Override public String idPrefix() { return "NTF"; }

    @Override
    protected void writeFields(JsonObject o) {
        o.put("userId", userId).put("type", type).put("title", title).put("message", message)
         .put("link", link).put("read", read).put("dedupeKey", dedupeKey);
    }

    @Override
    protected void readFields(JsonObject o) {
        userId = o.getString("userId");
        type = o.getEnum("type", NotificationType.class, NotificationType.SYSTEM);
        title = o.getString("title");
        message = o.getString("message");
        link = o.getString("link");
        read = o.getBoolean("read", false);
        dedupeKey = o.getString("dedupeKey");
    }

    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }
    public NotificationType getType() { return type; }
    public void setType(NotificationType type) { this.type = type; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }
    public String getLink() { return link; }
    public void setLink(String link) { this.link = link; }
    public boolean isRead() { return read; }
    public void setRead(boolean read) { this.read = read; }
    public String getDedupeKey() { return dedupeKey; }
    public void setDedupeKey(String dedupeKey) { this.dedupeKey = dedupeKey; }
}
