package com.campusmate.exception;

/** 401 - the user is not logged in (or the credentials are wrong). */
public class UnauthorizedException extends AppException {
    public UnauthorizedException(String message) { super(401, message); }
}
