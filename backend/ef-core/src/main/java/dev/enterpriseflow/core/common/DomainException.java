package dev.enterpriseflow.core.common;

/**
 * Base class for expected business errors. Each carries a stable machine-readable {@code code}
 * that the API puts in its error response, so clients never have to parse messages.
 */
public abstract class DomainException extends RuntimeException {

    private final String code;

    protected DomainException(String code, String message) {
        super(message);
        this.code = code;
    }

    public String getCode() {
        return code;
    }
}
