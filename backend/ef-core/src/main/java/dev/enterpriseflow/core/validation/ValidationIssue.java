package dev.enterpriseflow.core.validation;

import java.util.UUID;

/** Outcome of one check. {@code ruleId} is set for validation rules, null for workflow business rules. */
public record ValidationIssue(UUID ruleId, String source, String code, String field, String message,
                              String rejectedValue, Severity severity, boolean passed) {

    public static final String SOURCE_VALIDATION = "VALIDATION";
    public static final String SOURCE_WORKFLOW = "WORKFLOW";

    public boolean isBlocking() {
        return !passed && severity == Severity.ERROR;
    }
}
