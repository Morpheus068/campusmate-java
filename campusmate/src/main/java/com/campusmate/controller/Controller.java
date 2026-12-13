package com.campusmate.controller;

import com.campusmate.AppContext;
import com.campusmate.web.ApiResponse;
import com.campusmate.web.Router;

/**
 * Base class of all REST controllers. Each subclass registers its own
 * endpoints in register() - the router calls them polymorphically.
 */
public abstract class Controller {
    protected final AppContext app;

    protected Controller(AppContext app) { this.app = app; }

    public abstract void register(Router router);

    protected ApiResponse ok(String message, Object data) { return ApiResponse.ok(message, data); }

    protected ApiResponse created(String message, Object data) { return ApiResponse.created(message, data); }
}
