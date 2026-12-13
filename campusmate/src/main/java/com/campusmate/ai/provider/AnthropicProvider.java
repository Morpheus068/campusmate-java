package com.campusmate.ai.provider;

import com.campusmate.ai.AIMessage;
import com.campusmate.ai.AIProviderException;
import com.campusmate.ai.AIReply;
import com.campusmate.ai.ToolCall;
import com.campusmate.ai.tools.AITool;
import com.campusmate.json.JsonObject;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Talks Anthropic's Messages API format (Claude models). */
public class AnthropicProvider extends AbstractHttpAIProvider {

    public AnthropicProvider(String apiKey, String url, String model, int maxTokens) {
        super("Anthropic", apiKey, url, model, maxTokens);
    }

    @Override
    public AIReply complete(String systemPrompt, List<AIMessage> messages, List<AITool> tools) throws AIProviderException {
        List<Object> msgs = new ArrayList<>();
        List<Object> pendingResults = new ArrayList<>();
        for (AIMessage m : messages) {
            if (m.getKind() == AIMessage.Kind.TOOL_RESULT) {
                pendingResults.add(JsonObject.of("type", "tool_result", "tool_use_id", m.getToolCallId(), "content", m.getContent()));
                continue;
            }
            if (!pendingResults.isEmpty()) {
                msgs.add(JsonObject.of("role", "user", "content", new ArrayList<>(pendingResults)));
                pendingResults.clear();
            }
            if (m.getKind() == AIMessage.Kind.USER) {
                msgs.add(JsonObject.of("role", "user", "content", m.getContent()));
            } else {
                List<Object> blocks = new ArrayList<>();
                if (m.getContent() != null && !m.getContent().isBlank()) blocks.add(JsonObject.of("type", "text", "text", m.getContent()));
                for (ToolCall c : m.getToolCalls()) {
                    blocks.add(JsonObject.of("type", "tool_use", "id", c.getId(), "name", c.getName(), "input", c.getArguments()));
                }
                if (blocks.isEmpty()) blocks.add(JsonObject.of("type", "text", "text", "(no text)"));
                msgs.add(JsonObject.of("role", "assistant", "content", blocks));
            }
        }
        if (!pendingResults.isEmpty()) msgs.add(JsonObject.of("role", "user", "content", pendingResults));

        JsonObject body = JsonObject.of("model", model, "system", systemPrompt, "messages", msgs, "max_tokens", maxTokens);
        if (!tools.isEmpty()) {
            List<Object> defs = new ArrayList<>();
            for (AITool t : tools) {
                defs.add(JsonObject.of("name", t.getName(), "description", t.getDescription(), "input_schema", t.getParameters()));
            }
            body.put("tools", defs);
        }
        JsonObject res = postJson(Map.of("x-api-key", apiKey, "anthropic-version", "2023-06-01"), body);
        StringBuilder text = new StringBuilder();
        List<ToolCall> calls = new ArrayList<>();
        for (JsonObject block : res.getObjectList("content")) {
            String type = block.getString("type", "");
            if (type.equals("text")) text.append(block.getString("text", ""));
            if (type.equals("tool_use")) calls.add(new ToolCall(block.getString("id"), block.getString("name"), block.getObject("input")));
        }
        JsonObject usage = res.getObject("usage");
        return new AIReply(text.toString(), calls, (long) usage.getDouble("input_tokens", 0), (long) usage.getDouble("output_tokens", 0));
    }
}
