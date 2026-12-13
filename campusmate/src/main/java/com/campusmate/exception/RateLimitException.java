package com.campusmate.exception;

/** 429 - too many requests in a short time. */
public class RateLimitException extends AppException {
    public RateLimitException(String message) { super(429, message); }
}
