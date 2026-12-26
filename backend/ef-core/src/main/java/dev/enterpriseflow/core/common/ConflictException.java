package dev.enterpriseflow.core.common;

/** The request is valid but clashes with current state (duplicate, wrong status, stale version). */
public class ConflictException extends DomainException {

    public ConflictException(String code, String message) {
        super(code, message);
    }
}
