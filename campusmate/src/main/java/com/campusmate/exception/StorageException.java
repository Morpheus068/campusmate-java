package com.campusmate.exception;

/** 500 - something went wrong while reading or writing a JSON data file. */
public class StorageException extends AppException {
    public StorageException(String message, Throwable cause) {
        super(500, message);
        initCause(cause);
    }
}
