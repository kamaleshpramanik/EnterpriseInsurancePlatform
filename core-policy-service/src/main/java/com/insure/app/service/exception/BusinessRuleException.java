package com.insure.app.service.exception;

/** A request that is well-formed but breaks a business rule, e.g. approving a claim on a cancelled policy. */
public class BusinessRuleException extends RuntimeException {
    public BusinessRuleException(String message) {
        super(message);
    }
}
