package dev.enterpriseflow.api.error;

import dev.enterpriseflow.core.auth.AuthenticationFailedException;
import dev.enterpriseflow.core.common.ConflictException;
import dev.enterpriseflow.core.common.DomainException;
import dev.enterpriseflow.core.common.ForbiddenOperationException;
import dev.enterpriseflow.core.common.InvalidRequestException;
import dev.enterpriseflow.core.common.NotFoundException;
import dev.enterpriseflow.core.common.RequestContext;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.mapping.PropertyReferenceException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/**
 * Turns every exception into an RFC 7807 response with a stable {@code code}, the request's
 * {@code correlationId} and, for validation, field-level {@code errors} (docs/04-api-contracts.md).
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    public record FieldViolation(String field, String code, String message, Object rejectedValue) {
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ProblemDetail handleBeanValidation(MethodArgumentNotValidException ex) {
        List<FieldViolation> errors = ex.getBindingResult().getFieldErrors().stream()
                .map(fe -> new FieldViolation(fe.getField(), fe.getCode(), fe.getDefaultMessage(),
                        safeValue(fe.getRejectedValue(), fe.getField())))
                .toList();
        ProblemDetail p = problem(HttpStatus.UNPROCESSABLE_ENTITY, "VALIDATION_FAILED", "Validation failed",
                errors.size() + " field error(s)");
        p.setProperty("errors", errors);
        return p;
    }

    @ExceptionHandler(InvalidRequestException.class)
    public ProblemDetail handleInvalid(InvalidRequestException ex) {
        ProblemDetail p = problem(HttpStatus.UNPROCESSABLE_ENTITY, ex.getCode(), "Request rejected", ex.getMessage());
        if (ex.getField() != null) {
            p.setProperty("errors", List.of(new FieldViolation(ex.getField(), ex.getCode(), ex.getMessage(), null)));
        }
        return p;
    }

    @ExceptionHandler(NotFoundException.class)
    public ProblemDetail handleNotFound(NotFoundException ex) {
        return problem(HttpStatus.NOT_FOUND, ex.getCode(), "Not found", ex.getMessage());
    }

    @ExceptionHandler(ConflictException.class)
    public ProblemDetail handleConflict(ConflictException ex) {
        return problem(HttpStatus.CONFLICT, ex.getCode(), "Conflict", ex.getMessage());
    }

    @ExceptionHandler(ForbiddenOperationException.class)
    public ProblemDetail handleForbiddenOperation(ForbiddenOperationException ex) {
        return problem(HttpStatus.FORBIDDEN, ex.getCode(), "Forbidden", ex.getMessage());
    }

    @ExceptionHandler(AuthenticationFailedException.class)
    public ProblemDetail handleAuthFailed(AuthenticationFailedException ex) {
        HttpStatus status = switch (ex.getCode()) {
            case "ACCOUNT_LOCKED" -> HttpStatus.LOCKED;
            case "ACCOUNT_DISABLED" -> HttpStatus.FORBIDDEN;
            default -> HttpStatus.UNAUTHORIZED;
        };
        return problem(status, ex.getCode(), "Authentication failed", ex.getMessage());
    }

    /** Fallback for any other DomainException subclass added later. */
    @ExceptionHandler(DomainException.class)
    public ProblemDetail handleDomain(DomainException ex) {
        return problem(HttpStatus.BAD_REQUEST, ex.getCode(), "Request rejected", ex.getMessage());
    }

    /** Thrown by @PreAuthorize; must be handled here or the catch-all below would turn it into a 500. */
    @ExceptionHandler(AccessDeniedException.class)
    public ProblemDetail handleAccessDenied(AccessDeniedException ex) {
        return problem(HttpStatus.FORBIDDEN, "FORBIDDEN", "Forbidden", "You do not have permission for this action");
    }

    @ExceptionHandler(OptimisticLockingFailureException.class)
    public ProblemDetail handleOptimisticLock(OptimisticLockingFailureException ex) {
        return problem(HttpStatus.CONFLICT, "STALE_DATA", "Conflict",
                "The record was changed by someone else. Reload and try again.");
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ProblemDetail handleIntegrity(DataIntegrityViolationException ex) {
        log.warn("Data integrity violation: {}", ex.getMostSpecificCause().getMessage());
        return problem(HttpStatus.CONFLICT, "DATA_CONFLICT", "Conflict",
                "The request conflicts with existing data (for example a duplicate value)");
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class,
            PropertyReferenceException.class, MissingRequestHeaderException.class})
    public ProblemDetail handleBadRequest(Exception ex) {
        return problem(HttpStatus.BAD_REQUEST, "MALFORMED_REQUEST", "Bad request",
                ex instanceof HttpMessageNotReadableException ? "Request body is missing or not valid JSON"
                        : ex.getMessage());
    }

    /** Spring MVC's own errors (404 route, 405 method, 415 media type, missing param). */
    @ExceptionHandler({NoResourceFoundException.class, HttpRequestMethodNotSupportedException.class,
            HttpMediaTypeNotSupportedException.class, MissingServletRequestParameterException.class})
    public ProblemDetail handleSpringMvc(Exception ex) {
        ProblemDetail body = ((ErrorResponse) ex).getBody();
        enrich(body, "HTTP_" + body.getStatus());
        return body;
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ProblemDetail handleTooLarge(MaxUploadSizeExceededException ex) {
        return problem(HttpStatus.PAYLOAD_TOO_LARGE, "FILE_TOO_LARGE", "File too large",
                "The uploaded file exceeds the size limit");
    }

    @ExceptionHandler(Exception.class)
    public ProblemDetail handleUnexpected(Exception ex) {
        log.error("Unhandled error", ex);
        return problem(HttpStatus.INTERNAL_SERVER_ERROR, "INTERNAL_ERROR", "Internal error",
                "An unexpected error occurred. Quote the correlationId when reporting it.");
    }

    private static ProblemDetail problem(HttpStatus status, String code, String title, String detail) {
        ProblemDetail p = ProblemDetail.forStatusAndDetail(status, detail);
        p.setTitle(title);
        enrich(p, code);
        return p;
    }

    private static void enrich(ProblemDetail p, String code) {
        p.setProperty("code", code);
        p.setProperty("correlationId", MDC.get(RequestContext.CORRELATION_ID));
        p.setProperty("timestamp", Instant.now().toString());
    }

    /** Never echo passwords or tokens back in error responses. */
    private static Object safeValue(Object value, String field) {
        String f = field.toLowerCase();
        if (f.contains("password") || f.contains("token") || f.contains("secret")) {
            return null;
        }
        return value instanceof Map<?, ?> ? null : value;
    }
}
