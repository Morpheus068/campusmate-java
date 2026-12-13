package com.campusmate.controller;

import com.campusmate.AppContext;
import com.campusmate.json.Json;
import com.campusmate.json.JsonObject;
import com.campusmate.model.Student;
import com.campusmate.model.User;
import com.campusmate.web.HttpContext;
import com.campusmate.web.RawResponse;
import com.campusmate.web.Router;
import com.campusmate.web.Session;
import com.campusmate.web.SessionManager;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.Base64;
import java.util.Locale;

/** POST /api/auth/login, POST /api/auth/logout, GET /api/auth/me, POST /api/auth/change-password, and Google OAuth. */
public class AuthController extends Controller {

    private static final String OAUTH_STATE_COOKIE = "CM_OAUTH_STATE";
    private static final SecureRandom RNG = new SecureRandom();
    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();

    public AuthController(AppContext app) { super(app); }

    @Override
    public void register(Router r) {
        r.publicRoute("GET", "/api/health", ctx -> JsonObject.of("status", "UP", "app", "CampusMate"));
        r.publicRoute("POST", "/api/auth/login", this::login);
        r.publicRoute("GET", "/api/auth/google", this::googleStart);
        r.publicRoute("GET", "/api/auth/google/callback", this::googleCallback);
        r.post("/api/auth/logout", this::logout);
        r.get("/api/auth/me", this::me);
        r.post("/api/auth/change-password", ctx -> {
            JsonObject b = ctx.json();
            app.auth.changePassword(ctx.user(), b.getString("currentPassword"), b.getString("newPassword"));
            return ok("Password changed", null);
        });
    }

    private Object login(HttpContext ctx) throws Exception {
        JsonObject b = ctx.json();
        User user = app.auth.login(b.getString("username"), b.getString("password"), ctx.clientIp());
        Session s = startUserSession(ctx, user);
        return ok("Welcome, " + user.getFullName(), session(user, s));
    }

    private Object googleStart(HttpContext ctx) {
        String clientId = app.config.get("GOOGLE_CLIENT_ID", "");
        String clientSecret = app.config.get("GOOGLE_CLIENT_SECRET", "");
        if (clientId.isBlank() || clientSecret.isBlank()) {
            return loginErrorRedirect("Google Sign-In is not configured on the server yet.");
        }
        String redirectUri = resolveRedirectUri(ctx);
        String primaryDomain = allowedDomains()[0];
        String state = randomToken();
        ctx.setCookie(OAUTH_STATE_COOKIE, OAUTH_STATE_COOKIE + "=" + state + "; Path=/; HttpOnly; SameSite=Lax; Max-Age=600");

        String authUrl = "https://accounts.google.com/o/oauth2/v2/auth"
                + "?client_id=" + enc(clientId)
                + "&redirect_uri=" + enc(redirectUri)
                + "&response_type=code"
                + "&scope=" + enc("openid email profile")
                + "&hd=" + enc(primaryDomain)
                + "&prompt=select_account"
                + "&state=" + enc(state);
        return RawResponse.redirect(authUrl);
    }

    private Object googleCallback(HttpContext ctx) throws Exception {
        String oauthError = ctx.query("error");
        if (oauthError != null && !oauthError.isBlank()) {
            return loginErrorRedirect("Google sign-in was cancelled or denied.");
        }
        String code = ctx.query("code");
        String state = ctx.query("state");
        String expectedState = ctx.cookie(OAUTH_STATE_COOKIE);
        ctx.setCookie(OAUTH_STATE_COOKIE, OAUTH_STATE_COOKIE + "=; Path=/; HttpOnly; SameSite=Lax; Max-Age=0");
        if (code == null || code.isBlank() || state == null || !state.equals(expectedState)) {
            return loginErrorRedirect("Invalid or expired Google sign-in state. Please try again.");
        }

        String clientId = app.config.get("GOOGLE_CLIENT_ID", "");
        String clientSecret = app.config.get("GOOGLE_CLIENT_SECRET", "");
        if (clientId.isBlank() || clientSecret.isBlank()) {
            return loginErrorRedirect("Google Sign-In is not configured on the server.");
        }

        String form = "code=" + enc(code)
                + "&client_id=" + enc(clientId)
                + "&client_secret=" + enc(clientSecret)
                + "&redirect_uri=" + enc(resolveRedirectUri(ctx))
                + "&grant_type=authorization_code";

        HttpRequest tokenReq = HttpRequest.newBuilder(URI.create("https://oauth2.googleapis.com/token"))
                .timeout(Duration.ofSeconds(15))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(form))
                .build();
        HttpResponse<String> tokenRes = HTTP.send(tokenReq, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        if (tokenRes.statusCode() < 200 || tokenRes.statusCode() >= 300) {
            return loginErrorRedirect("Could not complete Google token exchange. Check Redirect URI and Client Secret.");
        }
        JsonObject tokenJson = Json.parseObject(tokenRes.body());
        String accessToken = tokenJson.getString("access_token");
        if (accessToken == null || accessToken.isBlank()) {
            return loginErrorRedirect("Google did not return an access token.");
        }

        HttpRequest userReq = HttpRequest.newBuilder(URI.create("https://openidconnect.googleapis.com/v1/userinfo"))
                .timeout(Duration.ofSeconds(15))
                .header("Authorization", "Bearer " + accessToken)
                .GET()
                .build();
        HttpResponse<String> userRes = HTTP.send(userReq, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        if (userRes.statusCode() < 200 || userRes.statusCode() >= 300) {
            return loginErrorRedirect("Could not fetch your Google profile.");
        }
        JsonObject profile = Json.parseObject(userRes.body());
        String email = profile.getString("email", "").trim().toLowerCase(Locale.ROOT);
        boolean verified = profile.getBoolean("email_verified", false);
        if (!verified || email.isBlank() || !isAllowedUniversityEmail(email)) {
            return loginErrorRedirect("Only verified @" + allowedDomains()[0] + " university emails are allowed.");
        }

        String fullName = profile.getString("name", "");
        User user = app.auth.loginOrRegisterGoogleUser(email, fullName);
        startUserSession(ctx, user);
        return RawResponse.redirect("/app");
    }

    private Session startUserSession(HttpContext ctx, User user) {
        app.sessions.destroy(ctx.cookie(SessionManager.COOKIE)); // prevent session fixation
        Session s = app.sessions.create(user);
        ctx.setCookie(SessionManager.COOKIE, SessionManager.COOKIE + "=" + s.getToken()
                + "; Path=/; HttpOnly; SameSite=Lax; Max-Age=7200");
        if (user instanceof Student) { // auto-pilot runs in the background on login
            Student st = (Student) user;
            Thread t = new Thread(() -> {
                try { app.automation.runFor(st); } catch (RuntimeException ignored) { /* logged by engine */ }
            }, "automation-login");
            t.setDaemon(true);
            t.start();
        }
        return s;
    }

    private String resolveRedirectUri(HttpContext ctx) {
        String configured = app.config.get("GOOGLE_REDIRECT_URI", "");
        if (!configured.isBlank()) return configured;
        String host = ctx.header("X-Forwarded-Host");
        if (host == null || host.isBlank()) host = ctx.header("Host");
        if (host == null || host.isBlank()) host = "localhost:" + app.config.port();
        String proto = ctx.header("X-Forwarded-Proto");
        if (proto == null || proto.isBlank()) proto = host.startsWith("localhost") ? "http" : "https";
        return proto + "://" + host + "/api/auth/google/callback";
    }

    private String[] allowedDomains() {
        String raw = app.config.get("ALLOWED_EMAIL_DOMAIN", "diu.edu.bd");
        String[] parts = raw.toLowerCase(Locale.ROOT).split(",");
        for (int i = 0; i < parts.length; i++) parts[i] = parts[i].trim().replaceFirst("^@", "");
        return parts;
    }

    private boolean isAllowedUniversityEmail(String email) {
        int at = email.lastIndexOf('@');
        if (at < 0) return false;
        String domain = email.substring(at + 1);
        for (String allowed : allowedDomains()) {
            if (!allowed.isBlank() && domain.equals(allowed)) return true;
        }
        return false;
    }

    private static RawResponse loginErrorRedirect(String message) {
        return RawResponse.redirect("/?error=" + enc(message));
    }

    private static String enc(String v) {
        return URLEncoder.encode(v == null ? "" : v, StandardCharsets.UTF_8);
    }

    private static String randomToken() {
        byte[] b = new byte[24];
        RNG.nextBytes(b);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(b);
    }

    private Object logout(HttpContext ctx) {
        app.sessions.destroy(ctx.cookie(SessionManager.COOKIE));
        ctx.setCookie(SessionManager.COOKIE, SessionManager.COOKIE + "=; Path=/; HttpOnly; SameSite=Lax; Max-Age=0");
        return ok("Signed out", null);
    }

    private Object me(HttpContext ctx) {
        return session(ctx.user(), ctx.session());
    }

    private JsonObject session(User user, Session s) {
        return JsonObject.of("user", user.toApiJson().put("initials", user.getInitials()),
                "csrfToken", s.getCsrfToken(), "role", user.getRole(), "permissions", user.getRole().getPermissions(),
                "universityName", app.settings.get().getUniversityName(),
                "aiConfigured", app.aiProvider.isConfigured());
    }
}
