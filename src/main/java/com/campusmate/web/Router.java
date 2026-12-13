package com.campusmate.web;

import com.campusmate.model.enums.Role;
import java.util.ArrayList;
import java.util.List;

/** Keeps the list of routes and finds the one that matches a request. */
public class Router {
    private final List<Route> routes = new ArrayList<>();

    // Overloaded registration methods. No roles = any logged-in user.
    public void get(String path, RouteHandler h, Role... roles) { routes.add(new Route("GET", path, roles, h, false)); }
    public void post(String path, RouteHandler h, Role... roles) { routes.add(new Route("POST", path, roles, h, false)); }
    public void put(String path, RouteHandler h, Role... roles) { routes.add(new Route("PUT", path, roles, h, false)); }
    public void delete(String path, RouteHandler h, Role... roles) { routes.add(new Route("DELETE", path, roles, h, false)); }

    /** A route that works without logging in (login, csrf, health). */
    public void publicRoute(String method, String path, RouteHandler h) { routes.add(new Route(method, path, new Role[0], h, true)); }

    public Route find(String method, String path, java.util.Map<String, String> paramsOut) {
        for (Route r : routes) {
            java.util.Map<String, String> p = r.match(method, path);
            if (p != null) { paramsOut.putAll(p); return r; }
        }
        return null;
    }

    public boolean pathExists(String path) {
        for (Route r : routes) if (r.pathMatches(path)) return true;
        return false;
    }

    public int size() { return routes.size(); }
}
