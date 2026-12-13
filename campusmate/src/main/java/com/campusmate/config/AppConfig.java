package com.campusmate.config;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Reads configuration from environment variables, falling back to a local
 * ".env" file in the project folder. Secrets (like the AI API key) therefore
 * never appear in the source code or in the browser.
 */
public class AppConfig {

    private final Map<String, String> fileValues = new HashMap<>();

    public AppConfig() {
        loadDotEnv(Paths.get(".env"));
    }

    private void loadDotEnv(Path path) {
        if (!Files.exists(path)) return;
        try {
            List<String> lines = Files.readAllLines(path, StandardCharsets.UTF_8);
            for (String line : lines) {
                String t = line.trim();
                if (t.isEmpty() || t.startsWith("#") || !t.contains("=")) continue;
                int eq = t.indexOf('=');
                String key = t.substring(0, eq).trim();
                String value = t.substring(eq + 1).trim();
                if (value.length() >= 2 && (value.startsWith("\"") && value.endsWith("\"")
                        || value.startsWith("'") && value.endsWith("'"))) {
                    value = value.substring(1, value.length() - 1);
                }
                fileValues.put(key, value);
            }
        } catch (IOException e) {
            System.err.println("Could not read .env file: " + e.getMessage());
        }
    }

    /** Environment variable first, then .env file, then the default. */
    public String get(String key, String defaultValue) {
        String env = System.getenv(key);
        if (env != null && !env.isBlank()) return env.trim();
        String file = fileValues.get(key);
        if (file != null && !file.isBlank()) return file;
        return defaultValue;
    }

    public int getInt(String key, int defaultValue) {
        try { return Integer.parseInt(get(key, String.valueOf(defaultValue))); }
        catch (NumberFormatException e) { return defaultValue; }
    }

    public int port() { return getInt("PORT", 8080); }

    public Path dataDir() { return Paths.get(get("DATA_DIR", "data")); }

    public Path backupDir() { return Paths.get(get("BACKUP_DIR", "backups")); }

    public Path staticDir() { return Paths.get(get("STATIC_DIR", "src/main/resources/static")); }
}
