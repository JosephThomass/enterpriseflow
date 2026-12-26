package dev.enterpriseflow.core.workflow.rules;

public record RuleOutcome(boolean passed, String field, String message, String rejectedValue) {

    public static RuleOutcome pass() {
        return new RuleOutcome(true, null, null, null);
    }

    public static RuleOutcome fail(String field, String message, Object rejected) {
        return new RuleOutcome(false, field, message, rejected == null ? null : rejected.toString());
    }
}
