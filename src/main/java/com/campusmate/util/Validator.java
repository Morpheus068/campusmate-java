package com.campusmate.util;

import com.campusmate.exception.ValidationException;
import com.campusmate.json.JsonObject;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Collects validation errors for a request body, then throws one
 * ValidationException with all of them (so the user sees every problem at once).
 */
public class Validator {

    private final JsonObject body;
    private final List<String> errors = new ArrayList<>();

    public Validator(JsonObject body) { this.body = body == null ? new JsonObject() : body; }

    public String requiredString(String field, int min, int max) {
        String v = body.getString(field);
        if (v == null || v.trim().isEmpty()) { errors.add(field + " is required"); return null; }
        v = v.trim();
        if (v.length() < min) errors.add(field + " must be at least " + min + " characters");
        if (v.length() > max) errors.add(field + " must be at most " + max + " characters");
        return v;
    }

    public String optionalString(String field, int max) {
        String v = body.getString(field);
        if (v == null) return null;
        v = v.trim();
        if (v.length() > max) errors.add(field + " must be at most " + max + " characters");
        return v.isEmpty() ? null : v;
    }

    public double requiredDouble(String field, double min, double max) {
        Double v = body.getDoubleOrNull(field);
        if (v == null) { errors.add(field + " must be a number"); return min; }
        if (v < min || v > max) errors.add(field + " must be between " + fmt(min) + " and " + fmt(max));
        return v;
    }

    public int requiredInt(String field, int min, int max) {
        Double v = body.getDoubleOrNull(field);
        if (v == null || v != Math.floor(v)) { errors.add(field + " must be a whole number"); return min; }
        if (v < min || v > max) errors.add(field + " must be between " + min + " and " + max);
        return v.intValue();
    }

    public LocalDate requiredDate(String field) {
        try {
            LocalDate d = body.getDate(field);
            if (d == null) errors.add(field + " is required (YYYY-MM-DD)");
            return d;
        } catch (RuntimeException e) { errors.add(field + " must be a date (YYYY-MM-DD)"); return null; }
    }

    public LocalDate optionalDate(String field) {
        try { return body.getDate(field); }
        catch (RuntimeException e) { errors.add(field + " must be a date (YYYY-MM-DD)"); return null; }
    }

    public LocalTime requiredTime(String field) {
        try {
            LocalTime t = body.getTime(field);
            if (t == null) errors.add(field + " is required (HH:mm)");
            return t;
        } catch (RuntimeException e) { errors.add(field + " must be a time (HH:mm)"); return null; }
    }

    public LocalDateTime requiredDateTime(String field) {
        try {
            LocalDateTime t = body.getDateTime(field);
            if (t == null) errors.add(field + " is required (YYYY-MM-DDTHH:mm)");
            return t;
        } catch (RuntimeException e) { errors.add(field + " must be a date-time (YYYY-MM-DDTHH:mm)"); return null; }
    }

    public LocalDateTime optionalDateTime(String field) {
        try { return body.getDateTime(field); }
        catch (RuntimeException e) { errors.add(field + " must be a date-time (YYYY-MM-DDTHH:mm)"); return null; }
    }

    public <E extends Enum<E>> E requiredEnum(String field, Class<E> type) {
        E v = body.getEnum(field, type, null);
        if (v == null) errors.add(field + " must be one of " + java.util.Arrays.toString(type.getEnumConstants()));
        return v;
    }

    public <E extends Enum<E>> E optionalEnum(String field, Class<E> type, E defaultValue) {
        if (!body.has(field)) return defaultValue;
        E v = body.getEnum(field, type, null);
        if (v == null) { errors.add(field + " must be one of " + java.util.Arrays.toString(type.getEnumConstants())); return defaultValue; }
        return v;
    }

    public String email(String field, boolean required) {
        String v = required ? requiredString(field, 3, 120) : optionalString(field, 120);
        if (v != null && !v.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")) errors.add(field + " must be a valid email");
        return v;
    }

    public void check(boolean condition, String message) { if (!condition) errors.add(message); }

    public boolean hasErrors() { return !errors.isEmpty(); }

    public void throwIfInvalid() { if (!errors.isEmpty()) throw new ValidationException(errors); }

    private static String fmt(double d) { return d == Math.floor(d) ? String.valueOf((long) d) : String.valueOf(d); }
}
