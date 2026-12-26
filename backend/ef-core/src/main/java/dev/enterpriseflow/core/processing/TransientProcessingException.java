package dev.enterpriseflow.core.processing;

/** A temporary failure (timeout, unavailable dependency). Processing is retried with backoff. */
public class TransientProcessingException extends RuntimeException {

    public TransientProcessingException(String message) {
        super(message);
    }

    public TransientProcessingException(String message, Throwable cause) {
        super(message, cause);
    }
}
