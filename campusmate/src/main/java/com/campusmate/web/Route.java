package com.campusmate.web;

import com.campusmate.model.enums.Role;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/** One endpoint: HTTP method + path pattern (with {params}) + allowed roles + handler. */
public class Route {
    private final String method;
    private final String[] segments;
    private final Set<Role> roles;
    private final RouteHandler handler;
    private final boolean publicRoute;

    public Route(String method, String pattern, Role[] roles, RouteHandler handler, boolean publicRoute) {
        this.method = method;
        this.segments = split(pattern);
        this.roles = roles.length == 0 ? EnumSet.allOf(Role.class) : EnumSet.copyOf(java.util.Arrays.asList(roles));
        this.handler = handler;
        this.publicRoute = publicRoute;
    }

    /** Returns the path parameters if this route matches, otherwise null. */
    public Map<String, String> match(String method, String path) {
        if (!this.method.equals(method)) return null;
        String[] parts = split(path);
        if (parts.length != segments.length) return null;
        Map<String, String> params = new HashMap<>();
        for (int i = 0; i < parts.length; i++) {
            String seg = segments[i];
            if (seg.startsWith("{") && seg.endsWith("}")) params.put(seg.substring(1, seg.length() - 1), parts[i]);
            else if (!seg.equals(parts[i])) return null;
        }
        return params;
    }

    public boolean pathMatches(String path) {
        String[] parts = split(path);
        if (parts.length != segments.length) return false;
        for (int i = 0; i < parts.length; i++) {
            if (!(segments[i].startsWith("{") || segments[i].equals(parts[i]))) return false;
        }
        return true;
    }

    private static String[] split(String path) {
        String p = path.replaceAll("^/+|/+$", "");
        return p.isEmpty() ? new String[0] : p.split("/");
    }

    public Set<Role> getRoles() { return roles; }
    public RouteHandler getHandler() { return handler; }
    public boolean isPublic() { return publicRoute; }
    public String getMethod() { return method; }
}
