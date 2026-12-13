package com.campusmate.model;

import com.campusmate.json.JsonObject;

/** A record of who changed what (for administrators). */
public class AuditLog extends BaseEntity {
    private String actorId;
    private String actorName;
    private String action;
    private String entityType;
    private String entityId;
    private String details;

    @Override public String idPrefix() { return "AUD"; }

    @Override
    protected void writeFields(JsonObject o) {
        o.put("actorId", actorId).put("actorName", actorName).put("action", action)
         .put("entityType", entityType).put("entityId", entityId).put("details", details);
    }

    @Override
    protected void readFields(JsonObject o) {
        actorId = o.getString("actorId");
        actorName = o.getString("actorName");
        action = o.getString("action");
        entityType = o.getString("entityType");
        entityId = o.getString("entityId");
        details = o.getString("details");
    }

    public String getActorId() { return actorId; }
    public void setActorId(String actorId) { this.actorId = actorId; }
    public String getActorName() { return actorName; }
    public void setActorName(String actorName) { this.actorName = actorName; }
    public String getAction() { return action; }
    public void setAction(String action) { this.action = action; }
    public String getEntityType() { return entityType; }
    public void setEntityType(String entityType) { this.entityType = entityType; }
    public String getEntityId() { return entityId; }
    public void setEntityId(String entityId) { this.entityId = entityId; }
    public String getDetails() { return details; }
    public void setDetails(String details) { this.details = details; }
}
