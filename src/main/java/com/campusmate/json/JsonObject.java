package com.campusmate.json;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * A typed wrapper around a JSON object (a Map).
 *
 * OOP concepts: encapsulation (the map is private, access goes through typed getters),
 * method overloading (getString with/without default), fluent interface (put returns this).
 */
public class JsonObject implements JsonSerializable {

    private final Map<String, Object> map;

    public JsonObject() { this.map = new LinkedHashMap<>(); }

    private JsonObject(Map<String, Object> map) { this.map = map; }

    @SuppressWarnings("unchecked")
    public static JsonObject wrap(Object value) {
        if (value instanceof JsonObject) return (JsonObject) value;
        if (value instanceof Map) return new JsonObject((Map<String, Object>) value);
        return new JsonObject();
    }

    public static JsonObject of(Object... keyValues) {
        JsonObject o = new JsonObject();
        for (int i = 0; i + 1 < keyValues.length; i += 2) o.put(String.valueOf(keyValues[i]), keyValues[i + 1]);
        return o;
    }

    public JsonObject put(String key, Object value) {
        map.put(key, value);
        return this;
    }

    public boolean has(String key) { return map.containsKey(key) && map.get(key) != null; }

    public Object get(String key) { return map.get(key); }

    public Object remove(String key) { return map.remove(key); }

    public Set<String> keys() { return Collections.unmodifiableSet(map.keySet()); }

    public Map<String, Object> toMap() { return map; }

    @Override
    public Map<String, Object> toJson() { return map; }

    // ---------------------------------------------------------- typed getters

    public String getString(String key) { return getString(key, null); }

    public String getString(String key, String defaultValue) {
        Object v = map.get(key);
        if (v == null) return defaultValue;
        if (v instanceof Double) {
            double d = (Double) v;
            if (d == Math.rint(d)) return String.valueOf((long) d);
        }
        return v.toString();
    }

    public int getInt(String key, int defaultValue) {
        Object v = map.get(key);
        if (v instanceof Number) return ((Number) v).intValue();
        if (v instanceof String) {
            try { return Integer.parseInt(((String) v).trim()); } catch (NumberFormatException e) { return defaultValue; }
        }
        return defaultValue;
    }

    public double getDouble(String key, double defaultValue) {
        Object v = map.get(key);
        if (v instanceof Number) return ((Number) v).doubleValue();
        if (v instanceof String) {
            try { return Double.parseDouble(((String) v).trim()); } catch (NumberFormatException e) { return defaultValue; }
        }
        return defaultValue;
    }

    public Double getDoubleOrNull(String key) {
        Object v = map.get(key);
        if (v instanceof Number) return ((Number) v).doubleValue();
        if (v instanceof String && !((String) v).isBlank()) {
            try { return Double.parseDouble(((String) v).trim()); } catch (NumberFormatException e) { return null; }
        }
        return null;
    }

    public boolean getBoolean(String key, boolean defaultValue) {
        Object v = map.get(key);
        if (v instanceof Boolean) return (Boolean) v;
        if (v instanceof String) return Boolean.parseBoolean((String) v);
        return defaultValue;
    }

    public JsonObject getObject(String key) {
        Object v = map.get(key);
        return (v instanceof Map || v instanceof JsonObject) ? wrap(v) : new JsonObject();
    }

    @SuppressWarnings("unchecked")
    public List<Object> getArray(String key) {
        Object v = map.get(key);
        return v instanceof List ? (List<Object>) v : new ArrayList<>();
    }

    public List<JsonObject> getObjectList(String key) {
        List<JsonObject> out = new ArrayList<>();
        for (Object o : getArray(key)) if (o instanceof Map || o instanceof JsonObject) out.add(wrap(o));
        return out;
    }

    public List<String> getStringList(String key) {
        List<String> out = new ArrayList<>();
        for (Object o : getArray(key)) if (o != null) out.add(o.toString());
        return out;
    }

    public LocalDate getDate(String key) {
        String s = getString(key);
        if (s == null || s.isBlank()) return null;
        return LocalDate.parse(s.length() > 10 ? s.substring(0, 10) : s);
    }

    public LocalTime getTime(String key) {
        String s = getString(key);
        if (s == null || s.isBlank()) return null;
        return LocalTime.parse(s.length() == 5 ? s : s.substring(0, Math.min(8, s.length())));
    }

    public LocalDateTime getDateTime(String key) {
        String s = getString(key);
        if (s == null || s.isBlank()) return null;
        if (s.length() == 10) return LocalDate.parse(s).atStartOfDay();
        if (s.length() == 16) s = s + ":00";
        if (s.endsWith("Z")) s = s.substring(0, s.length() - 1);
        int dot = s.indexOf('.');
        if (dot > 0) s = s.substring(0, dot);
        return LocalDateTime.parse(s);
    }

    public <E extends Enum<E>> E getEnum(String key, Class<E> type, E defaultValue) {
        String s = getString(key);
        if (s == null) return defaultValue;
        try { return Enum.valueOf(type, s.trim().toUpperCase()); } catch (IllegalArgumentException e) { return defaultValue; }
    }

    @Override
    public String toString() { return Json.stringify(this); }
}
