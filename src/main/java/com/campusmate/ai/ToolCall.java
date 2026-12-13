package com.campusmate.ai;

import com.campusmate.json.JsonObject;

/** The AI asking us to run one of our tools with some arguments. */
public class ToolCall {
    private final String id;
    private final String name;
    private final JsonObject arguments;

    public ToolCall(String id, String name, JsonObject arguments) {
        this.id = id;
        this.name = name;
        this.arguments = arguments == null ? new JsonObject() : arguments;
    }

    public String getId() { return id; }
    public String getName() { return name; }
    public JsonObject getArguments() { return arguments; }
}
