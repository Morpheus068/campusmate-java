package com.campusmate.json;

import java.util.Map;

/**
 * Interface (abstraction): any class that can turn itself into JSON.
 * Entities, DTO-like results and JsonObject all implement it, so the
 * JSON writer can treat them polymorphically.
 */
public interface JsonSerializable {
    Map<String, Object> toJson();
}
