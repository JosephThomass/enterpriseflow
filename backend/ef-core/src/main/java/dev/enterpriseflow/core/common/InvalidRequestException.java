package dev.enterpriseflow.core.common;

/** A business rule rejected the input. {@code field} is optional and points at the offending field. */
public class InvalidRequestException extends DomainException {

    private final String field;

    public InvalidRequestException(String code, String message) {
        this(code, message, null);
    }

    public InvalidRequestException(String code, String message, String field) {
        super(code, message);
        this.field = field;
    }

    public String getField() {
        return field;
    }
}
