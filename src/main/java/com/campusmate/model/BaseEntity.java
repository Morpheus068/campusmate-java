package com.campusmate.model;

import com.campusmate.json.Json;
import com.campusmate.json.JsonObject;
import com.campusmate.json.JsonSerializable;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.Objects;

/**
 * Root of every stored record.
 *
 * OOP concepts:
 *  - Abstraction: abstract class with abstract methods writeFields/readFields.
 *  - Encapsulation: private fields, public getters/setters.
 *  - Template Method pattern: toJson() and loadFrom() are final and define the
 *    algorithm; subclasses only fill in their own fields.
 *  - Overriding Object methods: equals, hashCode, toString.
 */
public abstract class BaseEntity implements JsonSerializable {

    private String id;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    protected BaseEntity() {
        this.createdAt = LocalDateTime.now().withNano(0);
        this.updatedAt = this.createdAt;
    }

    /** Short prefix used when generating IDs, e.g. "CRS" for courses -> CRS-0001. */
    public abstract String idPrefix();

    /** Subclasses write their own fields into the JSON object. */
    protected abstract void writeFields(JsonObject o);

    /** Subclasses read their own fields back from JSON. */
    protected abstract void readFields(JsonObject o);

    @Override
    @SuppressWarnings("unchecked")
    public final Map<String, Object> toJson() {
        JsonObject o = new JsonObject();
        o.put("id", id);
        writeFields(o);
        o.put("createdAt", createdAt);
        o.put("updatedAt", updatedAt);
        return (Map<String, Object>) Json.normalize(o);
    }

    public final void loadFrom(JsonObject o) {
        this.id = o.getString("id");
        LocalDateTime c = o.getDateTime("createdAt");
        LocalDateTime u = o.getDateTime("updatedAt");
        if (c != null) this.createdAt = c;
        if (u != null) this.updatedAt = u;
        readFields(o);
    }

    /** What the REST API returns. Subclasses override to hide secrets (see User). */
    public JsonObject toApiJson() { return JsonObject.wrap(toJson()); }

    public void touch() { this.updatedAt = LocalDateTime.now().withNano(0); }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }

    @Override
    public boolean equals(Object other) {
        if (this == other) return true;
        if (other == null || getClass() != other.getClass()) return false;
        return Objects.equals(id, ((BaseEntity) other).id);
    }

    @Override
    public int hashCode() { return Objects.hashCode(id); }

    @Override
    public String toString() { return getClass().getSimpleName() + "[" + id + "]"; }
}
