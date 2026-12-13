package com.campusmate.exception;

/** 404 - the requested record does not exist. */
public class NotFoundException extends AppException {
    public NotFoundException(String what) { super(404, what + " not found"); }
}
