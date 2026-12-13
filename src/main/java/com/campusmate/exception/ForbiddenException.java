package com.campusmate.exception;

/** 403 - logged in, but not allowed to do this. */
public class ForbiddenException extends AppException {
    public ForbiddenException(String message) { super(403, message); }
}
