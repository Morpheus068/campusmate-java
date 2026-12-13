package com.campusmate.ai.tools;

import com.campusmate.json.JsonObject;
import com.campusmate.model.User;

/** Functional interface so tools can be written as lambdas. */
@FunctionalInterface
public interface ToolFunction {
    Object apply(User user, JsonObject args) throws Exception;
}
