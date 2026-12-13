package com.campusmate.model;

import com.campusmate.json.JsonObject;
import com.campusmate.model.enums.ReminderCategory;
import com.campusmate.model.enums.ReminderSource;
import java.time.LocalDateTime;

/** A personal reminder (made by the user, by the automation engine, or by CampusMate AI). */
public class Reminder extends BaseEntity {
    private String userId;
    private String title;
    private String notes;
    private ReminderCategory category = ReminderCategory.PERSONAL;
    private LocalDateTime dueAt;
    private boolean completed;
    private ReminderSource source = ReminderSource.MANUAL;
    private String sourceKey;

    @Override public String idPrefix() { return "REM"; }

    @Override
    protected void writeFields(JsonObject o) {
        o.put("userId", userId).put("title", title).put("notes", notes).put("category", category)
         .put("dueAt", dueAt).put("completed", completed).put("source", source).put("sourceKey", sourceKey);
    }

    @Override
    protected void readFields(JsonObject o) {
        userId = o.getString("userId");
        title = o.getString("title");
        notes = o.getString("notes", "");
        category = o.getEnum("category", ReminderCategory.class, ReminderCategory.PERSONAL);
        dueAt = o.getDateTime("dueAt");
        completed = o.getBoolean("completed", false);
        source = o.getEnum("source", ReminderSource.class, ReminderSource.MANUAL);
        sourceKey = o.getString("sourceKey");
    }

    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
    public ReminderCategory getCategory() { return category; }
    public void setCategory(ReminderCategory category) { this.category = category; }
    public LocalDateTime getDueAt() { return dueAt; }
    public void setDueAt(LocalDateTime dueAt) { this.dueAt = dueAt; }
    public boolean isCompleted() { return completed; }
    public void setCompleted(boolean completed) { this.completed = completed; }
    public ReminderSource getSource() { return source; }
    public void setSource(ReminderSource source) { this.source = source; }
    public String getSourceKey() { return sourceKey; }
    public void setSourceKey(String sourceKey) { this.sourceKey = sourceKey; }
}
