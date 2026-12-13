package com.campusmate.ai.provider;

import com.campusmate.config.AppConfig;

/**
 * Factory pattern: picks and builds the right provider from configuration.
 *
 * AI_PROVIDER = openai | gemini | groq | openrouter | ollama | anthropic | custom
 * AI_API_KEY  = secret key (not needed for local ollama)
 * AI_API_URL  = optional, overrides the preset endpoint
 * AI_MODEL    = optional, overrides the preset model
 */
public final class AIProviderFactory {

    private AIProviderFactory() { }

    public static AIProvider create(AppConfig config) {
        String provider = config.get("AI_PROVIDER", "openai").toLowerCase().trim();
        String key = config.get("AI_API_KEY", "");
        int maxTokens = config.getInt("AI_MAX_TOKENS", 1500);
        String url;
        String model;
        String label;
        switch (provider) {
            case "anthropic":
            case "claude":
                return new AnthropicProvider(key, config.get("AI_API_URL", "https://api.anthropic.com/v1/messages"),
                        config.get("AI_MODEL", "claude-haiku-5-5"), maxTokens);
            case "gemini":
            case "google":
                label = "Google Gemini";
                url = "https://generativelanguage.googleapis.com/v1beta/openai/chat/completions";
                model = "gemini-2.5-flash";
                break;
            case "groq":
                label = "Groq";
                url = "https://api.groq.com/openai/v1/chat/completions";
                model = "llama-3.3-70b-versatile";
                break;
            case "openrouter":
                label = "OpenRouter";
                url = "https://openrouter.ai/api/v1/chat/completions";
                model = "openai/gpt-4o-mini";
                break;
            case "ollama":
                label = "Ollama (local)";
                url = "http://localhost:11434/v1/chat/completions";
                model = "llama3.1";
                break;
            case "custom":
                label = "Custom (OpenAI-compatible)";
                url = "";
                model = "";
                break;
            default:
                label = "OpenAI";
                url = "https://api.openai.com/v1/chat/completions";
                model = "gpt-4o-mini";
        }
        return new OpenAICompatibleProvider(label, key, config.get("AI_API_URL", url), config.get("AI_MODEL", model), maxTokens);
    }
}
