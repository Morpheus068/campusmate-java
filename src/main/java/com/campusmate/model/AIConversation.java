package com.campusmate.model;

import com.campusmate.json.JsonObject;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * A chat with CampusMate AI. Each message is {role, content, at, actions[]}
 * where actions lists the things the AI actually did (e.g. "Created reminder").
 */
public class AIConversation extends BaseEntity {
    private String userId;
    private String title;
    private List<JsonObject> messages = new ArrayList<>();

    @Override public String idPrefix() { return "CNV"; }

    public void addMessage(String role, String content, List<JsonObject> actions) {
        JsonObject m = JsonObject.of("role", role, "content", content, "at", LocalDateTime.now().withNano(0).toString());
        if (actions != null && !actions.isEmpty()) m.put("actions", actions);
        messages.add(m);
        touch();
    }

    @Override
    protected void writeFields(JsonObject o) {
        o.put("userId", userId).put("title", title).put("messages", messages);
    }

    @Override
    protected void readFields(JsonObject o) {
        userId = o.getString("userId");
        title = o.getString("title", "New chat");
        messages = o.getObjectList("messages");
    }

    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public List<JsonObject> getMessages() { return messages; }
}
