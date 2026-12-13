package com.campusmate.web;

/**
 * Functional interface for an API endpoint. Controllers register lambdas
 * like {@code ctx -> service.list()}. The return value becomes the "data"
 * part of the JSON response (or an ApiResponse / RawResponse to take full control).
 */
@FunctionalInterface
public interface RouteHandler {
    Object handle(HttpContext ctx) throws Exception;
}
