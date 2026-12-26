package dev.enterpriseflow.core.workflow;

/** The predefined business rules a workflow can use (WF-3). */
public enum RuleType {
    AMOUNT_THRESHOLD,
    SUPPLIER_VERIFICATION,
    DUPLICATE_DETECTION,
    CURRENCY_VALIDATION,
    MANDATORY_FIELDS
}
