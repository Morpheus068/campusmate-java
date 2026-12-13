package com.campusmate.ai.provider;

import com.campusmate.ai.AIProviderException;
import com.campusmate.json.Json;
import com.campusmate.json.JsonObject;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;

/**
 * Shared HTTP logic for providers (inheritance for code reuse).
 * Subclasses only build the request body and parse the response.
 */
public abstract class AbstractHttpAIProvider implements AIProvider {

    protected final String apiKey;
    protected final String url;
    protected final String model;
    protected final int maxTokens;
    private final String displayName;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(15)).build();

    protected AbstractHttpAIProvider(String displayName, String apiKey, String url, String model, int maxTokens) {
        this.displayName = displayName;
        this.apiKey = apiKey;
        this.url = url;
        this.model = model;
        this.maxTokens = maxTokens;
    }

    @Override public String name() { return displayName; }

    @Override public String model() { return model; }

    @Override
    public boolean isConfigured() {
        boolean local = url != null && (url.contains("localhost") || url.contains("127.0.0.1"));
        return url != null && !url.isBlank() && model != null && !model.isBlank() && (local || (apiKey != null && !apiKey.isBlank()));
    }

    protected JsonObject postJson(Map<String, String> headers, JsonObject body) throws AIProviderException {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(90))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(Json.stringify(body)));
        headers.forEach(b::header);
        HttpResponse<String> res;
        try {
            res = http.send(b.build(), HttpResponse.BodyHandlers.ofString());
        } catch (IOException e) {
            throw new AIProviderException("Could not reach the AI service (" + e.getClass().getSimpleName() + "). Check your internet connection and AI_API_URL.", 502);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AIProviderException("AI request was interrupted", 502);
        }
        int code = res.statusCode();
        if (code >= 200 && code < 300) {
            try { return Json.parseObject(res.body()); }
            catch (RuntimeException e) { throw new AIProviderException("The AI service returned an unreadable response", 502); }
        }
        String detail = extractError(res.body());
        if (code == 401 || code == 403) throw new AIProviderException("The AI provider rejected the API key (" + code + "). Check AI_API_KEY. " + detail, 502);
        if (code == 404) throw new AIProviderException("AI endpoint or model not found (404). Check AI_API_URL and AI_MODEL. " + detail, 502);
        if (code == 429) throw new AIProviderException("The AI provider's rate limit or quota was reached. Try again later. " + detail, 429);
        throw new AIProviderException("AI provider error " + code + ". " + detail, 502);
    }

    private String extractError(String body) {
        try {
            JsonObject o = Json.parseObject(body);
            JsonObject err = o.getObject("error");
            String msg = err.getString("message", o.getString("message", ""));
            return msg.length() > 300 ? msg.substring(0, 300) : msg;
        } catch (RuntimeException e) {
            return "";
        }
    }
}
