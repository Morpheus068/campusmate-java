package com.campusmate.exception;

import java.util.ArrayList;
import java.util.List;

/**
 * Base class of the application's exception hierarchy (inheritance).
 * Every subclass carries the HTTP status the API should answer with,
 * so one central handler can turn any exception into a JSON error.
 */
public class AppException extends RuntimeException {
    private final int status;
    private final List<String> errors;

    public AppException(int status, String message) {
        this(status, message, new ArrayList<>());
    }

    public AppException(int status, String message, List<String> errors) {
        super(message);
        this.status = status;
        this.errors = errors == null ? new ArrayList<>() : errors;
    }

    public int getStatus() { return status; }

    public List<String> getErrors() { return errors; }
}
