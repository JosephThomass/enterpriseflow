package dev.enterpriseflow.core.transaction;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** A retry, automatic or manual, with its outcome (module I). */
@Entity
@Table(name = "retry_attempts")
public class RetryAttemptEntity {

    public static final String AUTOMATIC = "AUTOMATIC";
    public static final String MANUAL = "MANUAL";
    public static final String DLQ_REPROCESS = "DLQ_REPROCESS";

    @Id
    private UUID id;

    @Column(name = "transaction_id", nullable = false)
    private UUID transactionId;

    @Column(name = "attempt_number", nullable = false)
    private int attemptNumber;

    @Column(nullable = false)
    private String trigger;

    @Column(nullable = false)
    private String outcome;

    @Column(name = "error_message", columnDefinition = "text")
    private String errorMessage;

    @Column(name = "scheduled_at")
    private Instant scheduledAt;

    @Column(name = "executed_at", nullable = false)
    private Instant executedAt;

    @Column(name = "requested_by")
    private UUID requestedBy;

    protected RetryAttemptEntity() {
    }

    public RetryAttemptEntity(UUID transactionId, int attemptNumber, String trigger, String outcome,
                              String errorMessage, Instant scheduledAt, Instant executedAt, UUID requestedBy) {
        this.id = UUID.randomUUID();
        this.transactionId = transactionId;
        this.attemptNumber = attemptNumber;
        this.trigger = trigger;
        this.outcome = outcome;
        this.errorMessage = errorMessage;
        this.scheduledAt = scheduledAt;
        this.executedAt = executedAt;
        this.requestedBy = requestedBy;
    }

    public UUID getId() { return id; }
    public UUID getTransactionId() { return transactionId; }
    public int getAttemptNumber() { return attemptNumber; }
    public String getTrigger() { return trigger; }
    public String getOutcome() { return outcome; }
    public String getErrorMessage() { return errorMessage; }
    public Instant getScheduledAt() { return scheduledAt; }
    public Instant getExecutedAt() { return executedAt; }
    public UUID getRequestedBy() { return requestedBy; }
}
