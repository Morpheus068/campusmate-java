package com.campusmate.exception;

/** 503 - a required external service (e.g. the AI provider) is not configured or not reachable. */
public class ServiceUnavailableException extends AppException {
    public ServiceUnavailableException(String message) { super(503, message); }
}
