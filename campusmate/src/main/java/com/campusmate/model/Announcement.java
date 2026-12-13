package com.campusmate.model;

import com.campusmate.json.JsonObject;
import com.campusmate.model.enums.AnnouncementScope;

/** A notice targeted at the whole university or a part of it. */
public class Announcement extends BaseEntity {
    private String title;
    private String body;
    private AnnouncementScope scope = AnnouncementScope.UNIVERSITY;
    private String targetId;
    private String authorId;
    private String authorName;
    private boolean pinned;
    private boolean important;

    @Override public String idPrefix() { return "ANN"; }

    @Override
    protected void writeFields(JsonObject o) {
        o.put("title", title).put("body", body).put("scope", scope).put("targetId", targetId)
         .put("authorId", authorId).put("authorName", authorName).put("pinned", pinned).put("important", important);
    }

    @Override
    protected void readFields(JsonObject o) {
        title = o.getString("title");
        body = o.getString("body", "");
        scope = o.getEnum("scope", AnnouncementScope.class, AnnouncementScope.UNIVERSITY);
        targetId = o.getString("targetId");
        authorId = o.getString("authorId");
        authorName = o.getString("authorName");
        pinned = o.getBoolean("pinned", false);
        important = o.getBoolean("important", false);
    }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getBody() { return body; }
    public void setBody(String body) { this.body = body; }
    public AnnouncementScope getScope() { return scope; }
    public void setScope(AnnouncementScope scope) { this.scope = scope; }
    public String getTargetId() { return targetId; }
    public void setTargetId(String targetId) { this.targetId = targetId; }
    public String getAuthorId() { return authorId; }
    public void setAuthorId(String authorId) { this.authorId = authorId; }
    public String getAuthorName() { return authorName; }
    public void setAuthorName(String authorName) { this.authorName = authorName; }
    public boolean isPinned() { return pinned; }
    public void setPinned(boolean pinned) { this.pinned = pinned; }
    public boolean isImportant() { return important; }
    public void setImportant(boolean important) { this.important = important; }
}
