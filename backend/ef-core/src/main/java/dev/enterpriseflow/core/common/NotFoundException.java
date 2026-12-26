package dev.enterpriseflow.core.common;

public class NotFoundException extends DomainException {

    public NotFoundException(String entity, Object id) {
        super("NOT_FOUND", entity + " " + id + " was not found");
    }
}
