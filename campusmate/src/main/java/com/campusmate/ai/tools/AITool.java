package com.campusmate.ai.tools;

import com.campusmate.json.JsonObject;
import com.campusmate.model.User;

/**
 * A capability CampusMate AI can use: read data or perform an action.
 * The AI model decides WHEN to call a tool; our Java code decides WHAT
 * actually happens and enforces permissions (the tool only ever receives
 * the logged-in user, never another user's id).
 */
public abstract class AITool {
    private final String name;
    private final String description;
    private final JsonObject parameters;
    private final boolean writesData;

    protected AITool(String name, String description, JsonObject parameters, boolean writesData) {
        this.name = name;
        this.description = description;
        this.parameters = parameters;
        this.writesData = writesData;
    }

    /** Runs the tool for the given (already authenticated) user. */
    public abstract Object execute(User user, JsonObject args) throws Exception;

    /** Short human label shown in the chat as an "action chip". */
    public String label(JsonObject args) {
        return (writesData ? "Did: " : "Checked: ") + name.replace('_', ' ');
    }

    public String getName() { return name; }
    public String getDescription() { return description; }
    public JsonObject getParameters() { return parameters; }
    public boolean writesData() { return writesData; }
}
