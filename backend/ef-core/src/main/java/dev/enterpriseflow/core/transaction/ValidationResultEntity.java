package dev.enterpriseflow.core.transaction;

import dev.enterpriseflow.core.validation.ValidationIssue;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "validation_results")
public class ValidationResultEntity {

    @Id
    private UUID id;

    @Column(name = "transaction_id", nullable = false)
    private UUID transactionId;

    @Column(name = "rule_id")
    private UUID ruleId;

    @Column(nullable = false)
    private String source;

    @Column(nullable = false)
    private String code;

    private String field;

    @Column(columnDefinition = "text")
    private String message;

    @Column(name = "rejected_value")
    private String rejectedValue;

    @Column(nullable = false)
    private String severity;

    @Column(nullable = false)
    private boolean passed;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected ValidationResultEntity() {
    }

    public ValidationResultEntity(UUID transactionId, ValidationIssue issue, Instant now) {
        this.id = UUID.randomUUID();
        this.transactionId = transactionId;
        this.ruleId = issue.ruleId();
        this.source = issue.source();
        this.code = issue.code();
        this.field = issue.field();
        this.message = issue.message();
        this.rejectedValue = issue.rejectedValue();
        this.severity = issue.severity().name();
        this.passed = issue.passed();
        this.createdAt = now;
    }

    public String getSource() { return source; }
    public String getCode() { return code; }
    public String getField() { return field; }
    public String getMessage() { return message; }
    public String getRejectedValue() { return rejectedValue; }
    public String getSeverity() { return severity; }
    public boolean isPassed() { return passed; }
}
