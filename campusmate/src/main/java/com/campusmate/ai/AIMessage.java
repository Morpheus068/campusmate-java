package com.campusmate.ai;

import java.util.ArrayList;
import java.util.List;

/**
 * Provider-independent chat message. Each provider adapter converts these into
 * its own wire format (Adapter pattern).
 */
public class AIMessage {
    public enum Kind { USER, ASSISTANT, TOOL_RESULT }

    private final Kind kind;
    private final String content;
    private final List<ToolCall> toolCalls;
    private final String toolCallId;
    private final String toolName;

    private AIMessage(Kind kind, String content, List<ToolCall> toolCalls, String toolCallId, String toolName) {
        this.kind = kind;
        this.content = content;
        this.toolCalls = toolCalls == null ? new ArrayList<>() : toolCalls;
        this.toolCallId = toolCallId;
        this.toolName = toolName;
    }

    // Static factory methods instead of many constructors
    public static AIMessage user(String text) { return new AIMessage(Kind.USER, text, null, null, null); }

    public static AIMessage assistant(String text) { return new AIMessage(Kind.ASSISTANT, text, null, null, null); }

    public static AIMessage assistantWithTools(String text, List<ToolCall> calls) {
        return new AIMessage(Kind.ASSISTANT, text, calls, null, null);
    }

    public static AIMessage toolResult(ToolCall call, String resultJson) {
        return new AIMessage(Kind.TOOL_RESULT, resultJson, null, call.getId(), call.getName());
    }

    public Kind getKind() { return kind; }
    public String getContent() { return content; }
    public List<ToolCall> getToolCalls() { return toolCalls; }
    public String getToolCallId() { return toolCallId; }
    public String getToolName() { return toolName; }
}
