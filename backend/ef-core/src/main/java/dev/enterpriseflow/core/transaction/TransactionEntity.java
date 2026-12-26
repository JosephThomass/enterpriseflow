package dev.enterpriseflow.core.transaction;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

/** One invoice's processing transaction, with every field required by module H. */
@Entity
@Table(name = "transactions")
public class TransactionEntity {

    @Id
    private UUID id;

    @Column(name = "correlation_id", nullable = false)
    private String correlationId;

    @Column(name = "client_id", nullable = false)
    private UUID clientId;

    @Column(name = "invoice_id", nullable = false, unique = true)
    private UUID invoiceId;

    @Column(name = "invoice_number", nullable = false)
    private String invoiceNumber;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TransactionStatus status;

    @Column(name = "workflow_version_id")
    private UUID workflowVersionId;

    @Column(name = "submitted_at", nullable = false)
    private Instant submittedAt;

    @Column(name = "processing_started_at")
    private Instant processingStartedAt;

    @Column(name = "processed_at")
    private Instant processedAt;

    @Column(name = "processing_duration_ms")
    private Long processingDurationMs;

    @Column(name = "retry_count", nullable = false)
    private int retryCount;

    @Column(name = "next_attempt_at")
    private Instant nextAttemptAt;

    @Column(name = "failure_code")
    private String failureCode;

    @Column(name = "failure_reason", columnDefinition = "text")
    private String failureReason;

    @Version
    private long version;

    protected TransactionEntity() {
    }

    public TransactionEntity(UUID clientId, UUID invoiceId, String invoiceNumber, String correlationId, Instant now) {
        this.id = UUID.randomUUID();
        this.clientId = clientId;
        this.invoiceId = invoiceId;
        this.invoiceNumber = invoiceNumber;
        this.correlationId = correlationId;
        this.status = TransactionStatus.PENDING;
        this.submittedAt = now;
    }

    private void moveTo(TransactionStatus target) {
        if (!status.canTransitionTo(target)) {
            throw new IllegalStateException("Illegal transition " + status + " -> " + target + " for " + id);
        }
        status = target;
    }

    public void useWorkflowVersion(UUID workflowVersionId) {
        this.workflowVersionId = workflowVersionId;
    }

    public void complete(boolean success, Instant now, String failureCode, String failureReason) {
        moveTo(success ? TransactionStatus.SUCCESSFUL : TransactionStatus.FAILED);
        this.processedAt = now;
        this.processingDurationMs = processingStartedAt == null ? null
                : Duration.between(processingStartedAt, now).toMillis();
        this.failureCode = failureCode;
        this.failureReason = failureReason;
        this.nextAttemptAt = null;
    }

    public void scheduleRetry(Instant nextAttemptAt, String reason) {
        moveTo(TransactionStatus.RETRY_SCHEDULED);
        this.retryCount++;
        this.nextAttemptAt = nextAttemptAt;
        this.failureCode = "TRANSIENT_ERROR";
        this.failureReason = reason;
    }

    public void deadLetter(Instant now, String reason) {
        moveTo(TransactionStatus.DEAD_LETTER);
        this.processedAt = now;
        this.nextAttemptAt = null;
        this.failureCode = "RETRIES_EXHAUSTED";
        this.failureReason = reason;
    }

    /** Manual retry or DLQ reprocess: back to the queue with a fresh retry budget. */
    public void resetForReprocessing() {
        moveTo(TransactionStatus.PENDING);
        this.retryCount = 0;
        this.nextAttemptAt = null;
        this.processingStartedAt = null;
        this.processedAt = null;
        this.processingDurationMs = null;
        this.failureCode = null;
        this.failureReason = null;
    }

    public UUID getId() { return id; }
    public String getCorrelationId() { return correlationId; }
    public UUID getClientId() { return clientId; }
    public UUID getInvoiceId() { return invoiceId; }
    public String getInvoiceNumber() { return invoiceNumber; }
    public TransactionStatus getStatus() { return status; }
    public UUID getWorkflowVersionId() { return workflowVersionId; }
    public Instant getSubmittedAt() { return submittedAt; }
    public Instant getProcessingStartedAt() { return processingStartedAt; }
    public Instant getProcessedAt() { return processedAt; }
    public Long getProcessingDurationMs() { return processingDurationMs; }
    public int getRetryCount() { return retryCount; }
    public Instant getNextAttemptAt() { return nextAttemptAt; }
    public String getFailureCode() { return failureCode; }
    public String getFailureReason() { return failureReason; }
    public long getVersion() { return version; }
}
