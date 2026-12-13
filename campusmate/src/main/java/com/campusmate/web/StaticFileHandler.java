package com.campusmate.web;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Serves the HTML/CSS/JS frontend from the classpath folder "static/".
 * Only simple file names are allowed, so "../" path traversal is impossible.
 */
public class StaticFileHandler implements HttpHandler {

    private static final Pattern SAFE = Pattern.compile("^[A-Za-z0-9_\\-/]+(\\.[A-Za-z0-9]+)?$");
    private static final Map<String, String> TYPES = Map.of(
            "html", "text/html; charset=utf-8", "css", "text/css; charset=utf-8",
            "js", "text/javascript; charset=utf-8", "svg", "image/svg+xml", "png", "image/png",
            "ico", "image/x-icon", "json", "application/json", "webmanifest", "application/manifest+json");

    @Override
    public void handle(HttpExchange ex) throws IOException {
        try {
            String method = ex.getRequestMethod();
            if (!method.equals("GET") && !method.equals("HEAD")) { send(ex, 405, "text/plain", "Method not allowed".getBytes()); return; }
            String path = ex.getRequestURI().getPath();
            if (path.equals("/") || path.equals("/login")) path = "/index.html";
            if (path.equals("/app")) path = "/app.html";
            if (path.contains("..") || path.contains("//") || !SAFE.matcher(path).matches()) {
                send(ex, 400, "text/plain", "Bad path".getBytes());
                return;
            }
            try (InputStream in = StaticFileHandler.class.getResourceAsStream("/static" + path)) {
                if (in == null) {
                    send(ex, 404, "text/html; charset=utf-8",
                            "<h1>404</h1><p>Page not found. <a href=\"/\">Go home</a></p>".getBytes(StandardCharsets.UTF_8));
                    return;
                }
                String ext = path.contains(".") ? path.substring(path.lastIndexOf('.') + 1) : "html";
                send(ex, 200, TYPES.getOrDefault(ext, "application/octet-stream"), in.readAllBytes());
            }
        } finally {
            ex.close();
        }
    }

    private void send(HttpExchange ex, int status, String type, byte[] bytes) throws IOException {
        SecurityHeaders.apply(ex.getResponseHeaders());
        ex.getResponseHeaders().set("Content-Type", type);
        ex.getResponseHeaders().set("Cache-Control", "no-cache");
        if (ex.getRequestMethod().equals("HEAD")) { ex.sendResponseHeaders(status, -1); return; }
        ex.sendResponseHeaders(status, bytes.length);
        try (OutputStream out = ex.getResponseBody()) { out.write(bytes); }
    }
}
