package com.campusmate.ai.tools;

import com.campusmate.exception.ValidationException;
import com.campusmate.json.JsonObject;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

/** Small helpers shared by the toolkits (keeps tool results compact to save tokens). */
final class ToolSupport {
    private ToolSupport() { }

    static JsonObject pick(JsonObject src, String... keys) {
        JsonObject o = new JsonObject();
        for (String k : keys) if (src.has(k)) o.put(k, src.get(k));
        return o;
    }

    static List<JsonObject> pickAll(List<JsonObject> list, String... keys) {
        return list.stream().map(o -> pick(o, keys)).collect(Collectors.toList());
    }

    static LocalDateTime dateTime(JsonObject args, String key) {
        try {
            LocalDateTime t = args.getDateTime(key);
            if (t == null) throw new ValidationException(key + " is required in format YYYY-MM-DDTHH:mm");
            return t;
        } catch (RuntimeException e) {
            if (e instanceof ValidationException) throw e;
            throw new ValidationException(key + " must be in format YYYY-MM-DDTHH:mm");
        }
    }
}
