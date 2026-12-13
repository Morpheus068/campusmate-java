package com.campusmate.exception;

import java.util.List;

/** 400 - the request body failed validation. */
public class ValidationException extends AppException {
    public ValidationException(List<String> errors) { super(400, "Validation failed", errors); }

    public ValidationException(String error) { super(400, "Validation failed", new java.util.ArrayList<>(List.of(error))); }
}
