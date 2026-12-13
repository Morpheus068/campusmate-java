package com.campusmate.ai.tools;

import com.campusmate.json.JsonObject;

/** Builds the chat label for a tool call from its arguments. */
@FunctionalInterface
public interface LabelFunction {
    String label(JsonObject args);
}
