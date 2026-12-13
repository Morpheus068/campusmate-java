package com.campusmate.ai.tools;

import com.campusmate.json.JsonObject;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Tiny helper to write JSON-Schema parameter definitions for tools. */
public final class Schema {
    private Schema() { }

    public static JsonObject none() { return JsonObject.of("type", "object", "properties", new JsonObject()); }

    /** object("a", string("..."), "b", integer("...")).required("a") style builder. */
    public static Obj object(Object... nameSchemaPairs) {
        Obj o = new Obj();
        for (int i = 0; i + 1 < nameSchemaPairs.length; i += 2) o.props.put((String) nameSchemaPairs[i], nameSchemaPairs[i + 1]);
        return o;
    }

    public static JsonObject string(String description) { return JsonObject.of("type", "string", "description", description); }

    public static JsonObject number(String description) { return JsonObject.of("type", "number", "description", description); }

    public static JsonObject integer(String description) { return JsonObject.of("type", "integer", "description", description); }

    public static JsonObject bool(String description) { return JsonObject.of("type", "boolean", "description", description); }

    public static JsonObject enumOf(String description, Object[] values) {
        List<String> names = new ArrayList<>();
        for (Object v : values) names.add(v.toString());
        return JsonObject.of("type", "string", "description", description, "enum", names);
    }

    public static JsonObject arrayOf(String description, JsonObject items) {
        return JsonObject.of("type", "array", "description", description, "items", items);
    }

    /** Builder (inner static class). */
    public static final class Obj {
        private final JsonObject props = new JsonObject();
        private final List<String> required = new ArrayList<>();

        public Obj required(String... names) { required.addAll(Arrays.asList(names)); return this; }

        public JsonObject build() {
            JsonObject o = JsonObject.of("type", "object", "properties", props);
            if (!required.isEmpty()) o.put("required", required);
            return o;
        }
    }
}
