package com.campusmate.ai.tools;

import com.campusmate.json.JsonObject;
import com.campusmate.model.User;

/** A concrete AITool whose behaviour is supplied as a lambda (composition over many tiny subclasses). */
public class FunctionTool extends AITool {
    private final ToolFunction function;
    private final LabelFunction labeler;

    public FunctionTool(String name, String description, JsonObject parameters, boolean writesData,
                        LabelFunction labeler, ToolFunction function) {
        super(name, description, parameters, writesData);
        this.function = function;
        this.labeler = labeler;
    }

    @Override
    public Object execute(User user, JsonObject args) throws Exception { return function.apply(user, args); }

    @Override
    public String label(JsonObject args) { return labeler == null ? super.label(args) : labeler.label(args); }
}
