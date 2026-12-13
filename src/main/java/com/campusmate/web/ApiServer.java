package com.campusmate.web;

import com.campusmate.exception.AppException;
import com.campusmate.json.Json;
import com.campusmate.json.JsonParseException;
import com.campusmate.model.User;
import com.campusmate.repository.UserRepository;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Handles every request under /api/.
 *
 * Request pipeline:
 *   1. find the route            -> 404 / 405
 *   2. load session + user       -> 401 if required and missing
 *   3. check the user's role     -> 403
 *   4. check the CSRF token for state-changing requests -> 403
 *   5. run the handler and wrap the result in the JSON envelope
 *   6. turn any exception into a clean JSON error (central exception handling)
 */
public class ApiServer implements HttpHandler {

    private static final Logger LOG = Logger.getLogger(ApiServer.class.getName());

    private final Router router;
    private final SessionManager sessions;
    private final UserRepository users;

    public ApiServer(Router router, SessionManager sessions, UserRepository users) {
        this.router = router;
        this.sessions = sessions;
        this.users = users;
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        HttpContext ctx = new HttpContext(exchange);
        try {
            Object result = process(ctx);
            if (result instanceof RawResponse) {
                sendRaw(ctx, (RawResponse) result);
                return;
            }
            ApiResponse response = result instanceof ApiResponse ? (ApiResponse) result : ApiResponse.ok(result);
            sendJson(ctx, response);
        } catch (AppException e) {
            sendJson(ctx, ApiResponse.error(e.getStatus(), e.getMessage(), e.getErrors()));
        } catch (JsonParseException e) {
            sendJson(ctx, ApiResponse.error(400, "Request body is not valid JSON", List.of(e.getMessage())));
        } catch (IllegalArgumentException e) {
            sendJson(ctx, ApiResponse.error(400, "Bad request", List.of(e.getMessage() == null ? "Invalid input" : e.getMessage())));
        } catch (Exception e) {
            LOG.log(Level.SEVERE, "Unhandled error on " + ctx.method() + " " + ctx.path(), e);
            sendJson(ctx, ApiResponse.error(500, "Something went wrong on the server. Please try again.", List.of()));
        } finally {
            exchange.close();
        }
    }

    private Object process(HttpContext ctx) throws Exception {
        Map<String, String> params = new HashMap<>();
        Route route = router.find(ctx.method(), ctx.path(), params);
        if (route == null) {
            if (router.pathExists(ctx.path())) throw new AppException(405, "Method not allowed");
            throw new AppException(404, "API endpoint not found");
        }
        ctx.pathParams().putAll(params);

        Session session = sessions.find(ctx.cookie(SessionManager.COOKIE));
        if (session != null) {
            User user = users.findById(session.getUserId()).orElse(null);
            if (user == null || !user.isActive()) {
                sessions.destroy(session.getToken());
                session = null;
            } else {
                ctx.setSession(session);
                ctx.setUser(user);
            }
        }

        if (!route.isPublic()) {
            if (session == null) throw new AppException(401, "Please sign in to continue");
            if (!route.getRoles().contains(session.getRole())) {
                throw new AppException(403, "You do not have permission to access this resource");
            }
            if (!ctx.method().equals("GET")) verifyCsrf(ctx, session);
        }
        return route.getHandler().handle(ctx);
    }

    private void verifyCsrf(HttpContext ctx, Session session) {
        String sent = ctx.header("X-CSRF-Token");
        boolean ok = sent != null && MessageDigest.isEqual(
                sent.getBytes(StandardCharsets.UTF_8), session.getCsrfToken().getBytes(StandardCharsets.UTF_8));
        if (!ok) throw new AppException(403, "Security token missing or expired. Please reload the page.");
    }

    private void addCommonHeaders(HttpContext ctx) {
        var h = ctx.exchange().getResponseHeaders();
        SecurityHeaders.apply(h);
        h.set("Cache-Control", "no-store");
        for (String cookie : ctx.responseCookies().values()) h.add("Set-Cookie", cookie);
    }

    private void sendJson(HttpContext ctx, ApiResponse response) throws IOException {
        addCommonHeaders(ctx);
        byte[] bytes = Json.stringify(response.getBody()).getBytes(StandardCharsets.UTF_8);
        ctx.exchange().getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        ctx.exchange().sendResponseHeaders(response.getStatus(), bytes.length);
        try (OutputStream out = ctx.exchange().getResponseBody()) { out.write(bytes); }
    }

    private void sendRaw(HttpContext ctx, RawResponse raw) throws IOException {
        addCommonHeaders(ctx);
        var h = ctx.exchange().getResponseHeaders();
        if (raw.getRedirectLocation() != null) {
            h.set("Location", raw.getRedirectLocation());
            ctx.exchange().sendResponseHeaders(raw.getStatus(), -1);
            return;
        }
        h.set("Content-Type", raw.getContentType());
        if (raw.getDownloadName() != null) {
            h.set("Content-Disposition", "attachment; filename=\"" + raw.getDownloadName().replaceAll("[^A-Za-z0-9._-]", "_") + "\"");
        }
        ctx.exchange().sendResponseHeaders(raw.getStatus(), raw.getBytes().length);
        try (OutputStream out = ctx.exchange().getResponseBody()) { out.write(raw.getBytes()); }
    }
}
