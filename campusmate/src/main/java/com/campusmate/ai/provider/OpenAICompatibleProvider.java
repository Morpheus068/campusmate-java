package com.campusmate.ai.provider;

import com.campusmate.ai.AIMessage;
import com.campusmate.ai.AIProviderException;
import com.campusmate.ai.AIReply;
import com.campusmate.ai.ToolCall;
import com.campusmate.ai.tools.AITool;
import com.campusmate.json.Json;
import com.campusmate.json.JsonObject;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Talks the OpenAI "chat completions" format. Many providers accept this
 * format: OpenAI, Google Gemini (OpenAI-compatible endpoint), Groq,
 * OpenRouter, and local Ollama.
 */
public class OpenAICompatibleProvider extends AbstractHttpAIProvider {

    public OpenAICompatibleProvider(String displayName, String apiKey, String url, String model, int maxTokens) {
        super(displayName, apiKey, url, model, maxTokens);
    }

    @Override
    public AIReply complete(String systemPrompt, List<AIMessage> messages, List<AITool> tools) throws AIProviderException {
        List<Object> msgs = new ArrayList<>();
        msgs.add(JsonObject.of("role", "system", "content", systemPrompt));
        for (AIMessage m : messages) {
            switch (m.getKind()) {
                case USER:
                    msgs.add(JsonObject.of("role", "user", "content", m.getContent()));
                    break;
                case ASSISTANT:
                    JsonObject a = JsonObject.of("role", "assistant", "content", m.getContent() == null ? "" : m.getContent());
                    if (!m.getToolCalls().isEmpty()) {
                        List<Object> calls = new ArrayList<>();
                        for (ToolCall c : m.getToolCalls()) {
                            calls.add(JsonObject.of("id", c.getId(), "type", "function",
                                    "function", JsonObject.of("name", c.getName(), "arguments", Json.stringify(c.getArguments()))));
                        }
                        a.put("tool_calls", calls);
                    }
                    msgs.add(a);
                    break;
                case TOOL_RESULT:
                    msgs.add(JsonObject.of("role", "tool", "tool_call_id", m.getToolCallId(), "content", m.getContent()));
                    break;
                default:
                    break;
            }
        }
        JsonObject body = JsonObject.of("model", model, "messages", msgs, "max_tokens", maxTokens, "temperature", 0.4);
        if (!tools.isEmpty()) {
            List<Object> defs = new ArrayList<>();
            for (AITool t : tools) {
                defs.add(JsonObject.of("type", "function", "function",
                        JsonObject.of("name", t.getName(), "description", t.getDescription(), "parameters", t.getParameters())));
            }
            body.put("tools", defs);
        }
        Map<String, String> headers = new HashMap<>();
        if (apiKey != null && !apiKey.isBlank()) headers.put("Authorization", "Bearer " + apiKey);
        JsonObject res = postJson(headers, body);

        List<JsonObject> choices = res.getObjectList("choices");
        if (choices.isEmpty()) throw new AIProviderException("The AI service returned no answer", 502);
        JsonObject message = choices.get(0).getObject("message");
        List<ToolCall> calls = new ArrayList<>();
        int i = 0;
        for (JsonObject c : message.getObjectList("tool_calls")) {
            JsonObject fn = c.getObject("function");
            JsonObject args;
            try {
                String raw = fn.getString("arguments", "{}");
                args = raw.isBlank() ? new JsonObject() : Json.parseObject(raw);
            } catch (RuntimeException e) {
                args = new JsonObject();
            }
            calls.add(new ToolCall(c.getString("id", "call_" + (i++)), fn.getString("name"), args));
        }
        JsonObject usage = res.getObject("usage");
        return new AIReply(message.getString("content", ""), calls,
                (long) usage.getDouble("prompt_tokens", 0), (long) usage.getDouble("completion_tokens", 0));
    }
}
