package com.campusmate.exception;

/** 409 - the request is valid but breaks an academic rule (credit limit, capacity...). */
public class BusinessRuleException extends AppException {
    public BusinessRuleException(String message) { super(409, message); }
}
