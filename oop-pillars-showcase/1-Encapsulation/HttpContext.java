package com.campusmate.web;

import com.campusmate.exception.ForbiddenException;
import com.campusmate.exception.UnauthorizedException;
import com.campusmate.exception.ValidationException;
import com.campusmate.json.Json;
import com.campusmate.json.JsonObject;
import com.campusmate.model.Admin;
import com.campusmate.model.Student;
import com.campusmate.model.Teacher;
import com.campusmate.model.User;
import com.sun.net.httpserver.HttpExchange;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/**
 * Everything a handler needs about the current request: path params, query
 * string, body, session and logged-in user. Wraps the JDK's HttpExchange so
 * controllers never deal with raw streams (encapsulation).
 */
public class HttpContext {

    private static final int MAX_BODY_BYTES = 2 * 1024 * 1024;

    private final HttpExchange exchange;
    private final Map<String, String> pathParams = new HashMap<>();
    private final Map<String, String> query = new HashMap<>();
    private String body;
    private JsonObject json;
    private Session session;
    private User user;
    private final Map<String, String> responseCookies = new HashMap<>();

    public HttpContext(HttpExchange exchange) {
        this.exchange = exchange;
        parseQuery(exchange.getRequestURI().getRawQuery());
    }

    private void parseQuery(String raw) {
        if (raw == null || raw.isEmpty()) return;
        for (String pair : raw.split("&")) {
            int eq = pair.indexOf('=');
            String k = eq < 0 ? pair : pair.substring(0, eq);
            String v = eq < 0 ? "" : pair.substring(eq + 1);
            query.put(URLDecoder.decode(k, StandardCharsets.UTF_8), URLDecoder.decode(v, StandardCharsets.UTF_8));
        }
    }

    public String method() { return exchange.getRequestMethod().toUpperCase(); }

    public String path() { return exchange.getRequestURI().getPath(); }

    public String header(String name) { return exchange.getRequestHeaders().getFirst(name); }

    public String clientIp() {
        return exchange.getRemoteAddress() == null ? "unknown" : exchange.getRemoteAddress().getAddress().getHostAddress();
    }

    public String param(String name) { return pathParams.get(name); }

    public Map<String, String> pathParams() { return pathParams; }

    public String query(String name) { return query.get(name); }

    public String query(String name, String def) {
        String v = query.get(name);
        return v == null || v.isBlank() ? def : v;
    }

    public int queryInt(String name, int def) {
        try { return Integer.parseInt(query(name, String.valueOf(def))); } catch (NumberFormatException e) { return def; }
    }

    public String body() throws IOException {
        if (body != null) return body;
        try (InputStream in = exchange.getRequestBody()) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            int total = 0;
            while ((n = in.read(buf)) != -1) {
                total += n;
                if (total > MAX_BODY_BYTES) throw new ValidationException("Request body is too large");
                out.write(buf, 0, n);
            }
            body = out.toString(StandardCharsets.UTF_8);
        }
        return body;
    }

    public JsonObject json() throws IOException {
        if (json != null) return json;
        String b = body();
        json = b == null || b.isBlank() ? new JsonObject() : Json.parseObject(b);
        return json;
    }

    public String cookie(String name) {
        String header = header("Cookie");
        if (header == null) return null;
        for (String part : header.split(";")) {
            String p = part.trim();
            int eq = p.indexOf('=');
            if (eq > 0 && p.substring(0, eq).equals(name)) return p.substring(eq + 1);
        }
        return null;
    }

    public void setCookie(String name, String headerValue) { responseCookies.put(name, headerValue); }

    public Map<String, String> responseCookies() { return responseCookies; }

    public HttpExchange exchange() { return exchange; }

    // ----------------------------------------------------- authenticated user

    public void setSession(Session session) { this.session = session; }
    public Session session() { return session; }
    public void setUser(User user) { this.user = user; }

    public User user() {
        if (user == null) throw new UnauthorizedException("Please sign in");
        return user;
    }

    public boolean isLoggedIn() { return user != null; }

    /** Down-casting helpers. The route roles already guarantee the type. */
    public Student student() {
        if (!(user() instanceof Student)) throw new ForbiddenException("Students only");
        return (Student) user;
    }

    public Teacher teacher() {
        if (!(user() instanceof Teacher)) throw new ForbiddenException("Teachers only");
        return (Teacher) user;
    }

    public Admin admin() {
        if (!(user() instanceof Admin)) throw new ForbiddenException("Administrators only");
        return (Admin) user;
    }
}
