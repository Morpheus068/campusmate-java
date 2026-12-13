package com.campusmate.web;

import com.campusmate.json.JsonObject;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;

/** The standard JSON envelope: {success, message, data | errors, timestamp}. */
public class ApiResponse {
    private final int status;
    private final JsonObject body;

    private ApiResponse(int status, JsonObject body) {
        this.status = status;
        this.body = body;
    }

    public static ApiResponse ok(Object data) { return ok("Operation completed successfully", data); }

    public static ApiResponse ok(String message, Object data) {
        return new ApiResponse(200, JsonObject.of("success", true, "message", message, "data", data, "timestamp", now()));
    }

    public static ApiResponse created(String message, Object data) {
        return new ApiResponse(201, JsonObject.of("success", true, "message", message, "data", data, "timestamp", now()));
    }

    public static ApiResponse error(int status, String message, List<String> errors) {
        return new ApiResponse(status, JsonObject.of("success", false, "message", message, "errors", errors, "timestamp", now()));
    }

    private static String now() { return OffsetDateTime.now().truncatedTo(ChronoUnit.SECONDS).toString(); }

    public int getStatus() { return status; }
    public JsonObject getBody() { return body; }
}
