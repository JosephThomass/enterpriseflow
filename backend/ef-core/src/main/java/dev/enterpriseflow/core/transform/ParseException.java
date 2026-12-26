package dev.enterpriseflow.core.transform;

import dev.enterpriseflow.core.common.InvalidRequestException;

/** A file could not be read at all (malformed XML, wrong CSV header...). */
public class ParseException extends InvalidRequestException {

    public ParseException(String message) {
        super("UNPARSEABLE_FILE", message, "file");
    }
}
