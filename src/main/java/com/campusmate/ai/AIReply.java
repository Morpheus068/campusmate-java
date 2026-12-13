package com.campusmate.ai;

import java.util.ArrayList;
import java.util.List;

/** What a provider returns: text and/or tool calls, plus token usage. */
public class AIReply {
    private final String text;
    private final List<ToolCall> toolCalls;
    private final long inputTokens;
    private final long outputTokens;

    public AIReply(String text, List<ToolCall> toolCalls, long inputTokens, long outputTokens) {
        this.text = text == null ? "" : text;
        this.toolCalls = toolCalls == null ? new ArrayList<>() : toolCalls;
        this.inputTokens = inputTokens;
        this.outputTokens = outputTokens;
    }

    public boolean wantsTools() { return !toolCalls.isEmpty(); }
    public String getText() { return text; }
    public List<ToolCall> getToolCalls() { return toolCalls; }
    public long getInputTokens() { return inputTokens; }
    public long getOutputTokens() { return outputTokens; }
}
