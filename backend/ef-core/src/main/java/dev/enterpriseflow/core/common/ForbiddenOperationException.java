package dev.enterpriseflow.core.common;

/** The caller is authenticated but this specific operation is not allowed (e.g. disabling yourself). */
public class ForbiddenOperationException extends DomainException {

    public ForbiddenOperationException(String code, String message) {
        super(code, message);
    }
}
